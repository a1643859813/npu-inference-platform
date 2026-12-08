package com.example.demo.runtime;

/**
 * Immutable input image payload passed to batch inference runtime executors.
 */
public record BatchInputImage(String originalFilename, byte[] content) {
}
