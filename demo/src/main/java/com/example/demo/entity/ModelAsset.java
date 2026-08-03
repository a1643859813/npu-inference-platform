package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 模型资产实体。
 *
 * 一条记录代表一个模型项目。
 *
 * 注意：
 * 这里不存具体 pth / onnx / hxnn 文件。
 * 具体文件版本放到下一阶段 model_version 表中。
 */
@TableName("model_asset")
public class ModelAsset {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /**
     * 模型名称。
     *
     * 例如：SAR船舶识别模型
     */
    private String name;

    /**
     * 任务类型。
     *
     * 例如：
     * SAR_CLASSIFICATION
     * IR_CLASSIFICATION
     * FUSION_DETECTION
     */
    private String taskType;

    /**
     * 模型描述。
     */
    private String description;

    private LocalDateTime createdTime;

    private LocalDateTime updatedTime;

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getTaskType() {
        return taskType;
    }

    public String getDescription() {
        return description;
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

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setTaskType(String taskType) {
        this.taskType = taskType;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setCreatedTime(LocalDateTime createdTime) {
        this.createdTime = createdTime;
    }

    public void setUpdatedTime(LocalDateTime updatedTime) {
        this.updatedTime = updatedTime;
    }
}