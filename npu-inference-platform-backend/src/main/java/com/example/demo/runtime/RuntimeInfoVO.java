package com.example.demo.runtime;

import java.util.List;

/**
 * Metadata describing an available compute runtime engine.
 */
public record RuntimeInfoVO(
        String runtimeType,
        String displayName,
        boolean available,
        boolean isDefault,
        List<String> nodes,
        String description
) {
}
