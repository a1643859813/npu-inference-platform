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
import java.time.LocalDateTime;
import java.util.List;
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

    private final ModelAssetMapper modelAssetMapper;
    private final ModelVersionMapper modelVersionMapper;
    public ModelAssetService(ModelAssetMapper modelAssetMapper,
                             ModelVersionMapper modelVersionMapper) {
        this.modelAssetMapper = modelAssetMapper;
        this.modelVersionMapper = modelVersionMapper;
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
     * 查询模型详情。
     */
    public ModelVO getModelDetail(Long userId, Long modelId) {

        ModelAsset model = getModelByIdAndCheckOwner(userId, modelId);

        return toVO(model);
    }

    /**
     * 修改模型。
     */
    public ModelVO updateModel(Long userId, Long modelId, UpdateModelRequest request) {

        ModelAsset model = getModelByIdAndCheckOwner(userId, modelId);

        model.setName(request.getName().trim());
        model.setTaskType(request.getTaskType().trim());
        model.setDescription(request.getDescription());
        model.setUpdatedTime(LocalDateTime.now());

        modelAssetMapper.updateById(model);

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