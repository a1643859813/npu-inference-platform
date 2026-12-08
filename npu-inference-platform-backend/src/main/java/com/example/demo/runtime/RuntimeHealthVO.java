package com.example.demo.runtime;

/**
 * Health check result for a compute runtime engine.
 */
public record RuntimeHealthVO(
        String runtimeType,
        String displayName,
        boolean available,
        String status,
        long latencyMs,
        String activeNode,
        String message
) {
}
