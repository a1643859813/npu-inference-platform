package com.example.demo.mq;

/**
 * Receipt returned immediately when an async task is accepted and queued into RabbitMQ.
 */
public record AsyncTaskReceiptVO(
        String taskType,
        Long taskId,
        String status,
        String requestId,
        String objectKey,
        String message
) {
}
