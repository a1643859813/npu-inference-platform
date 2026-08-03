package com.example.demo.service;

import com.example.demo.exception.BusinessException;
import org.springframework.stereotype.Service;

@Service
public class RateLimitService {

    private final RedisService redisService;

    public RateLimitService(RedisService redisService) {
        this.redisService = redisService;
    }

    public void checkRateLimit(String key, int maxCount, long seconds) {
        Long count = redisService.increment(key);

        if (count != null && count == 1) {
            redisService.expire(key, seconds);
        }

        if (count != null && count > maxCount) {
            throw new BusinessException("请求过于频繁，请稍后再试");
        }
    }
}
