package com.example.demo.service;

import com.example.demo.common.ErrorCode;
import com.example.demo.exception.BusinessException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;

/**
 * Atomic sliding-window rate limiter backed by Redis + Lua ZSET script.
 */
@Service
public class RateLimitService {

    private final StringRedisTemplate stringRedisTemplate;
    private final DefaultRedisScript<Long> slidingWindowScript;

    public RateLimitService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.slidingWindowScript = new DefaultRedisScript<>();
        this.slidingWindowScript.setLocation(new ClassPathResource("lua/sliding_window_rate_limit.lua"));
        this.slidingWindowScript.setResultType(Long.class);
    }

    public void checkRateLimit(String key, int maxCount, long seconds) {
        checkRateLimit(key, maxCount, seconds, "请求过于频繁，请稍后再试");
    }

    public void checkRateLimit(String key, int maxCount, long seconds, String message) {
        if (key == null || key.isBlank() || maxCount <= 0 || seconds <= 0) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        long windowMs = seconds * 1000L;
        String member = nowMs + "-" + UUID.randomUUID();

        Long allowed = stringRedisTemplate.execute(
                slidingWindowScript,
                Collections.singletonList(key),
                String.valueOf(nowMs),
                String.valueOf(windowMs),
                String.valueOf(maxCount),
                member
        );

        if (Long.valueOf(0L).equals(allowed)) {
            throw new BusinessException(
                    ErrorCode.RATE_LIMITED,
                    message == null || message.isBlank() ? ErrorCode.RATE_LIMITED.getDefaultMessage() : message
            );
        }
    }
}
