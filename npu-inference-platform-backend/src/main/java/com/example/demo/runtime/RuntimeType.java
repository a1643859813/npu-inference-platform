package com.example.demo.runtime;

import com.example.demo.exception.BusinessException;

import java.util.Locale;

/**
 * Supported compute runtime modes for model conversion and inference.
 */
public enum RuntimeType {
    SIMULATED_CLUSTER,
    SSH_EDGE_NPU;

    /**
     * Parses a runtime mode string (case-insensitive), returning null if input is blank.
     */
    public static RuntimeType fromNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (RuntimeType type : values()) {
            if (type.name().equals(normalized)) {
                return type;
            }
        }
        throw new BusinessException("不支持的算力执行引擎模式：" + value);
    }
}
