package com.example.demo.runtime;

/**
 * Execution output for a model conversion run.
 */
public record ConversionExecutionResult(
        boolean success,
        boolean timeout,
        Integer exitCode,
        String runtimeType,
        String nodeName,
        String command,
        String stdout,
        String stderr
) {
}
