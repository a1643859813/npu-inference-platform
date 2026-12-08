package com.example.demo.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Custom Micrometer / Prometheus business metrics for ModelForge async tasks, DLQ, watchdog, and MinIO.
 */
@Component
public class ModelForgeMetrics {

    private final MeterRegistry meterRegistry;

    @Autowired
    public ModelForgeMetrics(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this(meterRegistryProvider == null ? null : meterRegistryProvider.getIfAvailable());
    }

    public ModelForgeMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void recordTaskSubmitted(String taskType) {
        if (meterRegistry == null) {
            return;
        }
        Counter.builder("modelforge_async_tasks_submitted_total")
                .description("Total number of asynchronous inference/conversion tasks submitted")
                .tag("task_type", normalize(taskType))
                .register(meterRegistry)
                .increment();
    }

    public void recordTaskCompleted(String taskType, String status, long durationMs) {
        if (meterRegistry == null) {
            return;
        }
        String normalizedType = normalize(taskType);
        Counter.builder("modelforge_async_tasks_completed_total")
                .description("Total number of asynchronous tasks completed by terminal status")
                .tag("task_type", normalizedType)
                .tag("status", normalize(status))
                .register(meterRegistry)
                .increment();
        Timer.builder("modelforge_async_task_duration_seconds")
                .description("Execution latency of asynchronous tasks")
                .tag("task_type", normalizedType)
                .register(meterRegistry)
                .record(Math.max(0L, durationMs), TimeUnit.MILLISECONDS);
    }

    public void recordDlqMessage(String taskType) {
        if (meterRegistry == null) {
            return;
        }
        Counter.builder("modelforge_dlq_messages_total")
                .description("Total number of dead-letter messages captured")
                .tag("task_type", normalize(taskType))
                .register(meterRegistry)
                .increment();
    }

    public void recordDlqReplay(String taskType) {
        if (meterRegistry == null) {
            return;
        }
        Counter.builder("modelforge_dlq_replays_total")
                .description("Total number of dead-letter tasks replayed")
                .tag("task_type", normalize(taskType))
                .register(meterRegistry)
                .increment();
    }

    public void recordWatchdogRecovered(int count) {
        if (meterRegistry == null || count <= 0) {
            return;
        }
        Counter.builder("modelforge_watchdog_recovered_total")
                .description("Total number of stale RUNNING tasks recovered by watchdog")
                .register(meterRegistry)
                .increment(count);
    }

    public void recordMinioUpload(boolean deduplicated) {
        if (meterRegistry == null) {
            return;
        }
        Counter.builder("modelforge_minio_uploads_total")
                .description("Total number of MinIO object uploads requested")
                .register(meterRegistry)
                .increment();
        if (deduplicated) {
            Counter.builder("modelforge_minio_dedup_hits_total")
                    .description("Total number of MinIO uploads skipped via SHA-256 deduplication")
                    .register(meterRegistry)
                    .increment();
        }
    }

    private static String normalize(String value) {
        return (value == null || value.isBlank()) ? "UNKNOWN" : value.trim().toUpperCase();
    }
}
