package com.example.demo.runtime;

import com.example.demo.dto.BatchInferJsonResult;

/**
 * Execution output for a batch inference run.
 */
public record BatchInferenceExecutionResult(
        BatchInferJsonResult result,
        String runtimeType,
        String nodeName,
        String command,
        String stdout,
        String stderr,
        String resultJson
) {
}
