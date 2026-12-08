package com.example.demo.runtime;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration properties for pluggable compute runtime engines.
 */
@Component
@ConfigurationProperties(prefix = "compute.runtime")
public class ComputeRuntimeProperties {

    private String defaultMode = "SIMULATED_CLUSTER";

    private boolean allowFallbackToSimulated = true;

    private long simMinLatencyMs = 8L;

    private long simMaxLatencyMs = 28L;

    private double simFailureRate = 0.0;

    private List<String> simNodes = new ArrayList<>(List.of(
            "npu-sim-node-01",
            "npu-sim-node-02",
            "cpu-worker-01"
    ));

    public String getDefaultMode() {
        return defaultMode;
    }

    public void setDefaultMode(String defaultMode) {
        this.defaultMode = defaultMode;
    }

    public boolean isAllowFallbackToSimulated() {
        return allowFallbackToSimulated;
    }

    public void setAllowFallbackToSimulated(boolean allowFallbackToSimulated) {
        this.allowFallbackToSimulated = allowFallbackToSimulated;
    }

    public long getSimMinLatencyMs() {
        return simMinLatencyMs;
    }

    public void setSimMinLatencyMs(long simMinLatencyMs) {
        this.simMinLatencyMs = simMinLatencyMs;
    }

    public long getSimMaxLatencyMs() {
        return simMaxLatencyMs;
    }

    public void setSimMaxLatencyMs(long simMaxLatencyMs) {
        this.simMaxLatencyMs = simMaxLatencyMs;
    }

    public double getSimFailureRate() {
        return simFailureRate;
    }

    public void setSimFailureRate(double simFailureRate) {
        this.simFailureRate = simFailureRate;
    }

    public List<String> getSimNodes() {
        return simNodes;
    }

    public void setSimNodes(List<String> simNodes) {
        this.simNodes = simNodes;
    }
}
