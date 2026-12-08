package com.example.demo.runtime;

import com.example.demo.vo.SarInferResponse;

/**
 * Execution output for a single-image inference run.
 */
public record SingleInferenceExecutionResult(
        SarInferResponse response,
        String runtimeType,
        String nodeName,
        String command,
        String stdout,
        String stderr,
        String resultJson
) {
}
