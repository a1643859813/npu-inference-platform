package com.example.demo.common;

import com.example.demo.exception.BusinessException;

public enum TaskType {
    CONVERSION,
    DEPLOYMENT,
    BATCH_INFERENCE,
    COMPRESSION;

    public static TaskType parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException("taskType 不能为空");
        }

        try {
            return TaskType.valueOf(value.trim().toUpperCase());
        } catch (Exception e) {
            throw new BusinessException("不支持的任务类型：" + value);
        }
    }
}
