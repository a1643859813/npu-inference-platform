package com.example.demo.runtime;

import java.nio.file.Path;
import java.util.List;

/**
 * Pluggable compute runtime engine SPI for single inference, batch inference, and model conversion.
 */
public interface InferenceRuntimeExecutor {

    RuntimeType getType();

    String getDisplayName();

    String getDescription();

    List<String> getNodes();

    boolean isAvailable();

    RuntimeHealthVO healthCheck();

    SingleInferenceExecutionResult inferSingle(Path modelFile,
                                             String modelFilename,
                                             String imageFilename,
                                             byte[] imageBytes);

    BatchInferenceExecutionResult inferBatch(Path modelFile,
                                           String modelFilename,
                                           List<BatchInputImage> images);

    ConversionExecutionResult convertModel(Path sourceFile,
                                           Path outputFile,
                                           String conversionType,
                                           String targetFormat);
}
