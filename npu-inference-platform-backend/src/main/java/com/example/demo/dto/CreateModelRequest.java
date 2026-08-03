package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 创建模型请求。
 */
public class CreateModelRequest {

    @NotBlank(message = "模型名称不能为空")
    private String name;

    @NotBlank(message = "任务类型不能为空")
    private String taskType;

    private String description;

    public String getName() {
        return name;
    }

    public String getTaskType() {
        return taskType;
    }

    public String getDescription() {
        return description;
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
}