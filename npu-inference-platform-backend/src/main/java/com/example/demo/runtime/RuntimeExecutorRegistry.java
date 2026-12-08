package com.example.demo.runtime;

import com.example.demo.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Registry and resolver for pluggable compute runtime executors.
 */
@Component
public class RuntimeExecutorRegistry {

    private static final Logger log = LoggerFactory.getLogger(RuntimeExecutorRegistry.class);

    private final Map<RuntimeType, InferenceRuntimeExecutor> executors = new EnumMap<>(RuntimeType.class);
    private final ComputeRuntimeProperties properties;

    public RuntimeExecutorRegistry(List<InferenceRuntimeExecutor> executorList,
                                   ComputeRuntimeProperties properties) {
        this.properties = properties;
        if (executorList != null) {
            for (InferenceRuntimeExecutor executor : executorList) {
                executors.put(executor.getType(), executor);
            }
        }
    }

    /**
     * Resolves an executor for the requested mode (or configured default if blank),
     * optionally falling back to {@link RuntimeType#SIMULATED_CLUSTER} when unavailable.
     */
    public InferenceRuntimeExecutor resolve(String requestedMode) {
        RuntimeType targetType = RuntimeType.fromNullable(requestedMode);
        if (targetType == null) {
            targetType = RuntimeType.fromNullable(properties.getDefaultMode());
        }
        if (targetType == null) {
            targetType = RuntimeType.SIMULATED_CLUSTER;
        }

        InferenceRuntimeExecutor executor = executors.get(targetType);
        if (executor == null) {
            throw new BusinessException("未找到算力执行引擎：" + targetType.name());
        }

        if (!executor.isAvailable()) {
            if (properties.isAllowFallbackToSimulated()
                    && targetType != RuntimeType.SIMULATED_CLUSTER
                    && executors.containsKey(RuntimeType.SIMULATED_CLUSTER)) {
                log.warn("Requested runtime {} is unavailable, falling back to SIMULATED_CLUSTER", targetType);
                return executors.get(RuntimeType.SIMULATED_CLUSTER);
            }
            throw new BusinessException("算力执行引擎不可用：" + targetType.name());
        }

        return executor;
    }

    public List<RuntimeInfoVO> listRuntimes() {
        RuntimeType defaultType = RuntimeType.fromNullable(properties.getDefaultMode());
        if (defaultType == null) {
            defaultType = RuntimeType.SIMULATED_CLUSTER;
        }
        RuntimeType resolvedDefault = defaultType;
        return executors.values().stream()
                .map(exec -> new RuntimeInfoVO(
                        exec.getType().name(),
                        exec.getDisplayName(),
                        exec.isAvailable(),
                        exec.getType() == resolvedDefault,
                        exec.getNodes(),
                        exec.getDescription()
                ))
                .toList();
    }

    public RuntimeHealthVO healthCheck(String mode) {
        RuntimeType targetType = RuntimeType.fromNullable(mode);
        if (targetType == null) {
            targetType = RuntimeType.SIMULATED_CLUSTER;
        }
        InferenceRuntimeExecutor executor = executors.get(targetType);
        if (executor == null) {
            throw new BusinessException("未找到算力执行引擎：" + targetType.name());
        }
        return executor.healthCheck();
    }
}
