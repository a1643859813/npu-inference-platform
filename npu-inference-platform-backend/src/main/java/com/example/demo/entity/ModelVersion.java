package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模型版本实体。
 *
 * 一条记录代表一个具体模型文件版本。
 * 例如：
 * 1. 原始 pth
 * 2. 转换后的 onnx
 * 3. 板端 hxnn
 * 4. 剪枝版模型
 * 5. 量化版模型
 */
@TableName("model_version")
public class ModelVersion {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long modelId;

    private Long userId;

    /**
     * 版本名称。
     *
     * 例如：
     * v1-pth
     * v2-onnx
     * v3-hxnn
     */
    private String versionName;

    /**
     * 模型格式。
     *
     * PTH / ONNX / HXNN / PRUNED / QUANTIZED
     */
    private String format;

    /**
     * 用户上传时的原始文件名。
     */
    private String originalFilename;

    /**
     * 文件相对路径。
     *
     * 例如：
     * model-1/20260610_xxx_sar_res_preBuild.hxnn
     */
    private String filePath;

    /**
     * 模型文件 SHA-256 内容指纹。
     */
    private String fileSha256;

    /**
     * MinIO 对象存储键（models/sha256/<sha256><ext>）。
     */
    private String storageObjectKey;

    /**
     * 文件大小，单位字节。
     */
    private Long fileSize;

    /**
     * 模型精度。
     *
     * 可以先为空。
     */
    private BigDecimal accuracy;

    /**
     * 状态：
     * UPLOADED / CONVERTED / DEPLOYED / FAILED
     */
    private String status;

    private LocalDateTime createdTime;

    private LocalDateTime updatedTime;

    public Long getId() {
        return id;
    }

    public Long getModelId() {
        return modelId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getVersionName() {
        return versionName;
    }

    public String getFormat() {
        return format;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getFilePath() {
        return filePath;
    }

    public String getFileSha256() {
        return fileSha256;
    }

    public String getStorageObjectKey() {
        return storageObjectKey;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public BigDecimal getAccuracy() {
        return accuracy;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }

    public LocalDateTime getUpdatedTime() {
        return updatedTime;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setModelId(Long modelId) {
        this.modelId = modelId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setVersionName(String versionName) {
        this.versionName = versionName;
    }

    public void setFormat(String format) {
        this.format = format;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public void setFileSha256(String fileSha256) {
        this.fileSha256 = fileSha256;
    }

    public void setStorageObjectKey(String storageObjectKey) {
        this.storageObjectKey = storageObjectKey;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }

    public void setAccuracy(BigDecimal accuracy) {
        this.accuracy = accuracy;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setCreatedTime(LocalDateTime createdTime) {
        this.createdTime = createdTime;
    }

    public void setUpdatedTime(LocalDateTime updatedTime) {
        this.updatedTime = updatedTime;
    }
}