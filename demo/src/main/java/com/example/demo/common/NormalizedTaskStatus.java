package com.example.demo.common;

import com.example.demo.exception.BusinessException;

public enum NormalizedTaskStatus {
    PENDING,
    RUNNING,
    SUCCESS,
    FAILED,
    CANCELED;

    public static NormalizedTaskStatus fromRaw(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return PENDING;
        }

        String value = rawStatus.trim().toUpperCase();
        return switch (value) {
            case "CREATED", "PENDING" -> PENDING;
            case "RUNNING" -> RUNNING;
            case "SUCCESS", "COMPLETED", "PARTIAL_SUCCESS" -> SUCCESS;
            case "FAILED" -> FAILED;
            case "CANCELED", "CANCELLED" -> CANCELED;
            default -> PENDING;
        };
    }

    public static NormalizedTaskStatus parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            return NormalizedTaskStatus.valueOf(value.trim().toUpperCase());
        } catch (Exception e) {
            throw new BusinessException("不支持的统一任务状态：" + value);
        }
    }
}
