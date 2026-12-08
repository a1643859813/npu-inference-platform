package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.dto.UpdateModelVersionRequest;
import com.example.demo.entity.ModelAsset;
import com.example.demo.entity.ModelVersion;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.ModelAssetMapper;
import com.example.demo.mapper.ModelVersionMapper;
import com.example.demo.storage.MinioStorageService;
import com.example.demo.storage.StoredObjectVO;
import com.example.demo.vo.ModelVersionVO;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 模型版本管理服务。
 *
 * 负责：
 * 1. 上传模型版本文件
 * 2. 查询某个模型下的版本列表
 * 3. 查询版本详情
 * 4. 修改版本元信息
 * 5. 删除版本和本地文件
 */
@Service
public class ModelVersionService {

    private final ModelAssetMapper modelAssetMapper;

    private final ModelVersionMapper modelVersionMapper;

    private final MinioStorageService minioStorageService;

    @Value("${model.storage-dir}")
    private String modelStorageDir;

    public ModelVersionService(ModelAssetMapper modelAssetMapper,
                               ModelVersionMapper modelVersionMapper) {
        this(modelAssetMapper, modelVersionMapper, null);
    }

    @Autowired
    public ModelVersionService(ModelAssetMapper modelAssetMapper,
                               ModelVersionMapper modelVersionMapper,
                               ObjectProvider<MinioStorageService> minioStorageServiceProvider) {
        this.modelAssetMapper = modelAssetMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.minioStorageService = minioStorageServiceProvider == null ? null : minioStorageServiceProvider.getIfAvailable();
    }

    /**
     * 上传模型版本文件。
     */
    public ModelVersionVO uploadVersion(Long userId,
                                        Long modelId,
                                        String versionName,
                                        String format,
                                        BigDecimal accuracy,
                                        MultipartFile file) {

        checkUser(userId);

        ModelAsset model = getModelAndCheckOwner(userId, modelId);

        if (versionName == null || versionName.isBlank()) {
            throw new BusinessException("版本名称不能为空");
        }

        if (format == null || format.isBlank()) {
            throw new BusinessException("模型格式不能为空");
        }

        String normalizedFormat = normalizeFormat(format);

        if (file == null || file.isEmpty()) {
            throw new BusinessException("模型文件不能为空");
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null || originalFilename.isBlank()) {
            originalFilename = "unknown.model";
        }

        String safeOriginalFilename = sanitizeFilename(originalFilename);

        try {
            /**
             * 1. 准备存储目录：
             * D:/workspace/demo/model-files/model-1
             */
            Path rootDir = Paths.get(modelStorageDir).toAbsolutePath().normalize();

            Path modelDir = rootDir.resolve("model-" + model.getId()).normalize();

            if (!modelDir.startsWith(rootDir)) {
                throw new BusinessException("非法模型文件目录");
            }

            Files.createDirectories(modelDir);

            /**
             * 2. 生成存储文件名，避免重名覆盖。
             */
            String storedFilename = UUID.randomUUID().toString().replace("-", "")
                    + "_"
                    + safeOriginalFilename;

            Path targetPath = modelDir.resolve(storedFilename).normalize();

            if (!targetPath.startsWith(modelDir)) {
                throw new BusinessException("非法模型文件路径");
            }

            /**
             * 3. 计算 SHA-256 指纹、写入本地文件并在启用 MinIO 时执行内容寻址去重上传。
             */
            byte[] fileBytes = file.getBytes();
            String fileSha256 = MinioStorageService.sha256Hex(fileBytes);
            String storageObjectKey = null;

            Files.write(targetPath, fileBytes);

            if (minioStorageService != null && minioStorageService.isEnabled()) {
                StoredObjectVO stored = minioStorageService.uploadContentAddressed(
                        "models/sha256",
                        safeOriginalFilename,
                        fileBytes,
                        file.getContentType()
                );
                fileSha256 = stored.sha256();
                storageObjectKey = stored.objectKey();
            }

            /**
             * 4. 数据库存相对路径与对象存储指纹元数据。
             */
            String relativePath = "model-" + model.getId() + "/" + storedFilename;

            ModelVersion version = new ModelVersion();
            version.setModelId(model.getId());
            version.setUserId(userId);
            version.setVersionName(versionName.trim());
            version.setFormat(normalizedFormat);
            version.setOriginalFilename(safeOriginalFilename);
            version.setFilePath(relativePath);
            version.setFileSha256(fileSha256);
            version.setStorageObjectKey(storageObjectKey);
            version.setFileSize(file.getSize());
            version.setAccuracy(accuracy);
            version.setStatus("UPLOADED");
            version.setCreatedTime(LocalDateTime.now());
            version.setUpdatedTime(LocalDateTime.now());

            modelVersionMapper.insert(version);

            return toVO(version);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("上传模型版本失败：" + e.getMessage());
        }
    }

    /**
     * 查询某个模型下的版本列表。
     */
    public List<ModelVersionVO> listVersions(Long userId, Long modelId) {

        checkUser(userId);

        ModelAsset model = getModelAndCheckOwner(userId, modelId);

        LambdaQueryWrapper<ModelVersion> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(ModelVersion::getUserId, userId)
                .eq(ModelVersion::getModelId, model.getId())
                .orderByDesc(ModelVersion::getCreatedTime);

        List<ModelVersion> versions = modelVersionMapper.selectList(wrapper);

        return versions.stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    /**
     * 查询模型版本详情。
     */
    public ModelVersionVO getVersionDetail(Long userId, Long versionId) {

        ModelVersion version = getVersionAndCheckOwner(userId, versionId);

        return toVO(version);
    }

    /**
     * 获取模型版本的 MinIO 预签名下载链接。
     */
    public String getDownloadUrl(Long userId, Long versionId) {
        ModelVersion version = getVersionAndCheckOwner(userId, versionId);
        if (version.getStorageObjectKey() == null || version.getStorageObjectKey().isBlank()) {
            throw new BusinessException("该模型版本尚未同步至 MinIO 对象存储");
        }
        if (minioStorageService == null || !minioStorageService.isEnabled()) {
            throw new BusinessException("MinIO 对象存储未启用");
        }
        return minioStorageService.getPresignedUrl(version.getStorageObjectKey(), 0);
    }

    /**
     * 修改模型版本元信息。
     *
     * 不修改文件本身。
     */
    public ModelVersionVO updateVersion(Long userId,
                                        Long versionId,
                                        UpdateModelVersionRequest request) {

        ModelVersion version = getVersionAndCheckOwner(userId, versionId);

        version.setVersionName(request.getVersionName().trim());
        version.setFormat(normalizeFormat(request.getFormat()));
        version.setAccuracy(request.getAccuracy());
        version.setStatus(normalizeStatus(request.getStatus()));
        version.setUpdatedTime(LocalDateTime.now());

        modelVersionMapper.updateById(version);

        return toVO(version);
    }

    /**
     * 删除模型版本。
     *
     * 删除顺序：
     * 1. 删除本地文件
     * 2. 删除数据库记录
     *
     * 如果本地文件已经不存在，也允许删除数据库记录。
     */
    public void deleteVersion(Long userId, Long versionId) {

        ModelVersion version = getVersionAndCheckOwner(userId, versionId);

        try {
            Path filePath = resolveStoredFilePath(version.getFilePath());

            Files.deleteIfExists(filePath);

        } catch (Exception ignored) {
            /**
             * 文件删除失败不阻塞数据库记录删除。
             * 后续可以加日志。
             */
        }

        modelVersionMapper.deleteById(version.getId());
    }

    /**
     * 根据 modelId 查询模型，并校验归属。
     */
    private ModelAsset getModelAndCheckOwner(Long userId, Long modelId) {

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
     * 根据 versionId 查询版本，并校验归属。
     */
    private ModelVersion getVersionAndCheckOwner(Long userId, Long versionId) {

        checkUser(userId);

        if (versionId == null || versionId <= 0) {
            throw new BusinessException("模型版本 id 不合法");
        }

        ModelVersion version = modelVersionMapper.selectById(versionId);

        if (version == null) {
            throw new BusinessException("模型版本不存在");
        }

        if (!version.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该模型版本");
        }

        return version;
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
     * 规范化模型格式。
     */
    private String normalizeFormat(String format) {

        String value = format.trim().toUpperCase();

        if (!List.of("PTH", "ONNX", "HXNN", "PRUNED", "QUANTIZED").contains(value)) {
            throw new BusinessException("不支持的模型格式：" + format);
        }

        return value;
    }

    /**
     * 规范化状态。
     */
    private String normalizeStatus(String status) {

        String value = status.trim().toUpperCase();

        if (!List.of("UPLOADED", "CONVERTED", "DEPLOYED", "FAILED").contains(value)) {
            throw new BusinessException("不支持的模型状态：" + status);
        }

        return value;
    }

    /**
     * 清洗文件名。
     *
     * 避免文件名里出现中文、空格、特殊符号导致路径问题。
     */
    private String sanitizeFilename(String filename) {

        String safeName = Paths.get(filename).getFileName().toString();

        return safeName.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    /**
     * 根据数据库中的相对路径，解析出本机真实文件路径。
     */
    private Path resolveStoredFilePath(String relativePath) {

        Path rootDir = Paths.get(modelStorageDir).toAbsolutePath().normalize();

        Path filePath = rootDir.resolve(relativePath).normalize();

        if (!filePath.startsWith(rootDir)) {
            throw new BusinessException("非法模型文件路径");
        }

        return filePath;
    }

    /**
     * Entity 转 VO。
     */
    private ModelVersionVO toVO(ModelVersion version) {
        return new ModelVersionVO(
                version.getId(),
                version.getModelId(),
                version.getVersionName(),
                version.getFormat(),
                version.getOriginalFilename(),
                version.getFilePath(),
                version.getFileSha256(),
                version.getStorageObjectKey(),
                version.getFileSize(),
                version.getAccuracy(),
                version.getStatus(),
                version.getCreatedTime(),
                version.getUpdatedTime()
        );
    }
}