package com.example.demo.mq;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.demo.exception.BusinessException;
import com.example.demo.lock.DistributedLockService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Transactional Outbox service guaranteeing at-least-once RabbitMQ publication
 * even if the broker blips or JVM crashes immediately after DB commit.
 */
@Service
public class TaskOutboxService {

    private static final Logger log = LoggerFactory.getLogger(TaskOutboxService.class);
    private static final int MAX_RETRIES = 5;

    private final TaskOutboxMessageMapper outboxMapper;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final DistributedLockService distributedLockService;

    @Value("${npu.task.outbox-relay-enabled:true}")
    private boolean relayEnabled = true;

    @Autowired
    public TaskOutboxService(TaskOutboxMessageMapper outboxMapper,
                             RabbitTemplate rabbitTemplate,
                             ObjectMapper objectMapper,
                             ObjectProvider<DistributedLockService> lockServiceProvider) {
        this(outboxMapper, rabbitTemplate, objectMapper,
                lockServiceProvider == null ? null : lockServiceProvider.getIfAvailable());
    }

    public TaskOutboxService(TaskOutboxMessageMapper outboxMapper,
                             RabbitTemplate rabbitTemplate,
                             ObjectMapper objectMapper,
                             DistributedLockService distributedLockService) {
        this.outboxMapper = outboxMapper;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.distributedLockService = distributedLockService;
    }

    public TaskOutboxMessage savePending(AsyncTaskMessage message) {
        LocalDateTime now = LocalDateTime.now();
        TaskOutboxMessage outbox = new TaskOutboxMessage();
        outbox.setEventKey(message.getTaskType() + ":" + message.getTaskId() + ":" + message.getRequestId());
        outbox.setExchangeName(RabbitMqConfig.TASK_EXCHANGE);
        outbox.setRoutingKey(RabbitMqConfig.TASK_ROUTING_KEY);
        outbox.setTaskType(message.getTaskType());
        outbox.setTaskId(message.getTaskId());
        outbox.setPayloadJson(serialize(message));
        outbox.setStatus("PENDING");
        outbox.setRetryCount(0);
        outbox.setNextRetryTime(now);
        outbox.setCreatedTime(now);
        outboxMapper.insert(outbox);
        return outbox;
    }

    public void tryPublishNow(Long outboxId) {
        if (outboxId == null) {
            return;
        }
        TaskOutboxMessage outbox = outboxMapper.selectById(outboxId);
        if (outbox == null || !"PENDING".equals(outbox.getStatus())) {
            return;
        }
        publishAndMark(outbox);
    }

    @Scheduled(fixedDelayString = "${npu.task.outbox-relay-interval-ms:15000}", initialDelayString = "15000")
    public void scheduledRelay() {
        if (!relayEnabled) {
            return;
        }
        if (distributedLockService != null) {
            try {
                distributedLockService.tryLockAndRun("scheduler:task-outbox-relay", 0, 25, this::relayPendingMessages);
            } catch (BusinessException busy) {
                log.debug("Outbox relay skipped due to lock contention: {}", busy.getMessage());
            }
            return;
        }
        relayPendingMessages();
    }

    public int relayPendingMessages() {
        LocalDateTime now = LocalDateTime.now();
        List<TaskOutboxMessage> pending = outboxMapper.selectList(
                new LambdaQueryWrapper<TaskOutboxMessage>()
                        .eq(TaskOutboxMessage::getStatus, "PENDING")
                        .le(TaskOutboxMessage::getNextRetryTime, now)
                        .orderByAsc(TaskOutboxMessage::getId)
                        .last("LIMIT 50")
        );
        int sent = 0;
        for (TaskOutboxMessage outbox : pending) {
            if (publishAndMark(outbox)) {
                sent++;
            }
        }
        return sent;
    }

    private boolean publishAndMark(TaskOutboxMessage outbox) {
        LocalDateTime now = LocalDateTime.now();
        try {
            AsyncTaskMessage message = objectMapper.readValue(outbox.getPayloadJson(), AsyncTaskMessage.class);
            rabbitTemplate.convertAndSend(outbox.getExchangeName(), outbox.getRoutingKey(), message);
            int updated = outboxMapper.update(
                    null,
                    new LambdaUpdateWrapper<TaskOutboxMessage>()
                            .eq(TaskOutboxMessage::getId, outbox.getId())
                            .eq(TaskOutboxMessage::getStatus, "PENDING")
                            .set(TaskOutboxMessage::getStatus, "SENT")
                            .set(TaskOutboxMessage::getSentTime, now)
                            .set(TaskOutboxMessage::getLastError, null)
            );
            return updated > 0;
        } catch (Exception e) {
            int nextRetry = (outbox.getRetryCount() == null ? 0 : outbox.getRetryCount()) + 1;
            String nextStatus = nextRetry >= MAX_RETRIES ? "DEAD" : "PENDING";
            LocalDateTime nextTime = now.plusSeconds(15L * nextRetry);
            outboxMapper.update(
                    null,
                    new LambdaUpdateWrapper<TaskOutboxMessage>()
                            .eq(TaskOutboxMessage::getId, outbox.getId())
                            .eq(TaskOutboxMessage::getStatus, "PENDING")
                            .set(TaskOutboxMessage::getRetryCount, nextRetry)
                            .set(TaskOutboxMessage::getStatus, nextStatus)
                            .set(TaskOutboxMessage::getLastError, truncate(e.getMessage(), 1000))
                            .set(TaskOutboxMessage::getNextRetryTime, nextTime)
            );
            log.warn("Outbox publish failed id={} retry={}/{}: {}",
                    outbox.getId(), nextRetry, MAX_RETRIES, e.getMessage());
            return false;
        }
    }

    private String serialize(AsyncTaskMessage message) {
        try {
            return objectMapper.writeValueAsString(message);
        } catch (Exception e) {
            throw new BusinessException("序列化 Outbox 消息失败：" + e.getMessage());
        }
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
