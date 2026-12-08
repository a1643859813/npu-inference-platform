package com.example.demo.mq;

import com.example.demo.common.ErrorCode;
import com.example.demo.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Redis SETNX-based idempotency guard for asynchronous task submissions.
 */
@Service
public class TaskIdempotencyService {

    private final StringRedisTemplate stringRedisTemplate;
    private final long idempotencyTtlSeconds;

    public TaskIdempotencyService(
            StringRedisTemplate stringRedisTemplate,
            @Value("${modelforge.async.idempotency-ttl-seconds:600}") long idempotencyTtlSeconds) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.idempotencyTtlSeconds = idempotencyTtlSeconds > 0 ? idempotencyTtlSeconds : 600L;
    }

    public void acquireOrThrow(Long userId, String requestId) {
        if (requestId == null || requestId.isBlank()) {
            return;
        }
        String key = "idempotency:task:" + userId + ":" + requestId.trim();
        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(key, "LOCKED", Duration.ofSeconds(idempotencyTtlSeconds));
        if (!Boolean.TRUE.equals(acquired)) {
            throw new BusinessException(ErrorCode.CONFLICT, "重复请求：该任务已提交，请勿重复操作");
        }
    }
}
