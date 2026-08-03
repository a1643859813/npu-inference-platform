package com.example.demo.vo;

import java.time.LocalDateTime;

/**
 * 模型返回对象。
 */
public class ModelVO {

    private Long id;

    private String name;

    private String taskType;

    private String description;

    private LocalDateTime createdTime;

    private LocalDateTime updatedTime;

    public ModelVO(Long id,
                   String name,
                   String taskType,
                   String description,
                   LocalDateTime createdTime,
                   LocalDateTime updatedTime) {
        this.id = id;
        this.name = name;
        this.taskType = taskType;
        this.description = description;
        this.createdTime = createdTime;
        this.updatedTime = updatedTime;
    }

    public Long getId() {
        return id;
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
}