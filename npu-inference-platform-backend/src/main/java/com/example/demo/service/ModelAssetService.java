package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.dto.CreateModelRequest;
import com.example.demo.dto.UpdateModelRequest;
import com.example.demo.entity.ModelAsset;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.ModelAssetMapper;
import com.example.demo.vo.ModelVO;
import org.springframework.stereotype.Service;
import com.example.demo.entity.ModelVersion;
import com.example.demo.mapper.ModelVersionMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 模型资产管理服务。
 *
 * 负责：
 * 1. 创建模型
 * 2. 查询模型列表
 * 3. 查询模型详情
 * 4. 修改模型信息
 * 5. 删除模型
 */
@Service
public class ModelAssetService {

    private static final String NULL_CACHE_SENTINEL = "__NULL__";
    private static final long NULL_CACHE_TTL_SECONDS = 60L;
    private static final long BASE_CACHE_TTL_SECONDS = 600L;
    private static final long L1_DETAIL_TTL_SECONDS = 10L;

    private final ModelAssetMapper modelAssetMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final Cache<String, DetailCacheSlot> l1DetailCache = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(L1_DETAIL_TTL_SECONDS, TimeUnit.SECONDS)
            .build();

    public ModelAssetService(ModelAssetMapper modelAssetMapper,
                             ModelVersionMapper modelVersionMapper) {
        this(modelAssetMapper, modelVersionMapper, (StringRedisTemplate) null);
    }

    @Autowired
    public ModelAssetService(ModelAssetMapper modelAssetMapper,
                             ModelVersionMapper modelVersionMapper,
                             ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this(modelAssetMapper, modelVersionMapper,
                redisTemplateProvider == null ? null : redisTemplateProvider.getIfAvailable());
    }

    public ModelAssetService(ModelAssetMapper modelAssetMapper,
                             ModelVersionMapper modelVersionMapper,
                             StringRedisTemplate stringRedisTemplate) {
        this.modelAssetMapper = modelAssetMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /**
     * 创建模型。
     */
    public ModelVO createModel(Long userId, CreateModelRequest request) {

        checkUser(userId);

        ModelAsset model = new ModelAsset();
        model.setUserId(userId);
        model.setName(request.getName().trim());
        model.setTaskType(request.getTaskType().trim());
        model.setDescription(request.getDescription());
        model.setCreatedTime(LocalDateTime.now());
        model.setUpdatedTime(LocalDateTime.now());

        modelAssetMapper.insert(model);

        return toVO(model);
    }

    /**
     * 查询当前用户的模型列表。
     */
    public List<ModelVO> listModels(Long userId) {

        checkUser(userId);

        LambdaQueryWrapper<ModelAsset> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(ModelAsset::getUserId, userId)
                .orderByDesc(ModelAsset::getUpdatedTime);

        List<ModelAsset> models = modelAssetMapper.selectList(wrapper);

        return models.stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    /**
     * 查询模型详情（L1 Caffeine + L2 Redis Cache-Aside + 空值防穿透 + 随机 TTL 防雪崩）。
     */
    public ModelVO getModelDetail(Long userId, Long modelId) {
        checkUser(userId);
        if (modelId == null || modelId <= 0) {
            throw new BusinessException("模型 id 不合法");
        }

        String cacheKey = buildDetailCacheKey(userId, modelId);
        DetailCacheSlot l1Slot = l1DetailCache.getIfPresent(cacheKey);
        if (l1Slot != null) {
            if (l1Slot.notFound()) {
                throw new BusinessException("模型不存在");
            }
            return l1Slot.value();
        }

        if (stringRedisTemplate != null) {
            try {
                String cached = stringRedisTemplate.opsForValue().get(cacheKey);
                if (NULL_CACHE_SENTINEL.equals(cached)) {
                    l1DetailCache.put(cacheKey, new DetailCacheSlot(null, true));
                    throw new BusinessException("模型不存在");
                }
                if (cached != null && !cached.isBlank()) {
                    ModelVO vo = objectMapper.readValue(cached, ModelVO.class);
                    l1DetailCache.put(cacheKey, new DetailCacheSlot(vo, false));
                    return vo;
                }
            } catch (BusinessException e) {
                throw e;
            } catch (Exception ignored) {
            }
        }

        ModelAsset model = modelAssetMapper.selectById(modelId);
        if (model == null) {
            cacheNullSentinel(cacheKey);
            throw new BusinessException("模型不存在");
        }
        if (!model.getUserId().equals(userId)) {
            cacheNullSentinel(cacheKey);
            throw new BusinessException("无权访问该模型");
        }

        ModelVO vo = toVO(model);
        cacheModelDetail(cacheKey, vo);
        return vo;
    }

    /**
     * 修改模型（先更新 DB，再失效缓存）。
     */
    public ModelVO updateModel(Long userId, Long modelId, UpdateModelRequest request) {

        ModelAsset model = getModelByIdAndCheckOwner(userId, modelId);

        model.setName(request.getName().trim());
        model.setTaskType(request.getTaskType().trim());
        model.setDescription(request.getDescription());
        model.setUpdatedTime(LocalDateTime.now());

        modelAssetMapper.updateById(model);
        evictDetailCache(userId, modelId);

        return toVO(model);
    }

    /**
     * 删除模型。
     *
     * v0.1 阶段只有模型表，所以可以直接删。
     * v0.2 加入 model_version 后，要先检查是否存在模型版本。
     */
    public void deleteModel(Long userId, Long modelId) {

        ModelAsset model = getModelByIdAndCheckOwner(userId, modelId);

        LambdaQueryWrapper<ModelVersion> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(ModelVersion::getUserId, userId)
                .eq(ModelVersion::getModelId, model.getId());

        Long count = modelVersionMapper.selectCount(wrapper);

        if (count != null && count > 0) {
            throw new BusinessException("该模型下存在模型版本，请先删除模型版本");
        }

        modelAssetMapper.deleteById(model.getId());
        evictDetailCache(userId, modelId);
    }

    private String buildDetailCacheKey(Long userId, Long modelId) {
        return "cache:model:detail:" + userId + ":" + modelId;
    }

    private void cacheNullSentinel(String cacheKey) {
        l1DetailCache.put(cacheKey, new DetailCacheSlot(null, true));
        if (stringRedisTemplate == null) {
            return;
        }
        try {
            stringRedisTemplate.opsForValue()
                    .set(cacheKey, NULL_CACHE_SENTINEL, Duration.ofSeconds(NULL_CACHE_TTL_SECONDS));
        } catch (Exception ignored) {
        }
    }

    private void cacheModelDetail(String cacheKey, ModelVO vo) {
        l1DetailCache.put(cacheKey, new DetailCacheSlot(vo, false));
        if (stringRedisTemplate == null) {
            return;
        }
        try {
            long jitter = ThreadLocalRandom.current().nextLong(60L);
            String json = objectMapper.writeValueAsString(vo);
            stringRedisTemplate.opsForValue()
                    .set(cacheKey, json, Duration.ofSeconds(BASE_CACHE_TTL_SECONDS + jitter));
        } catch (Exception ignored) {
        }
    }

    private void evictDetailCache(Long userId, Long modelId) {
        String cacheKey = buildDetailCacheKey(userId, modelId);
        l1DetailCache.invalidate(cacheKey);
        if (stringRedisTemplate == null) {
            return;
        }
        try {
            stringRedisTemplate.delete(cacheKey);
        } catch (Exception ignored) {
        }
    }

    private record DetailCacheSlot(ModelVO value, boolean notFound) {
    }

    /**
     * 校验用户是否登录。
     */
    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }

    /**
     * 根据 id 查询模型，并校验归属。
     */
    private ModelAsset getModelByIdAndCheckOwner(Long userId, Long modelId) {

        checkUser(userId);

        if (modelId == null || modelId <= 0) {
            throw new BusinessException("模型 id 不合法");
        }

        ModelAsset model = modelAssetMapper.selectById(modelId);

        if (model == null) {
            throw new BusinessException("模型不存在");
        }

        if (!model.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该模型");
        }

        return model;
    }

    /**
     * Entity 转 VO。
     */
    private ModelVO toVO(ModelAsset model) {
        return new ModelVO(
                model.getId(),
                model.getName(),
                model.getTaskType(),
                model.getDescription(),
                model.getCreatedTime(),
                model.getUpdatedTime()
        );
    }
}