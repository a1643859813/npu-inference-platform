package com.example.demo.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * Redis 操作封装类。
 *
 * 必须理解：
 * - Redis 只能直接存字符串
 * - Java 对象要先转成 JSON 字符串再存
 * - 取出来时，再把 JSON 转回 Java 对象
 */
@Service
public class RedisService {

    private final StringRedisTemplate stringRedisTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public RedisService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }
    public boolean exists(String key) {
        Boolean result = stringRedisTemplate.hasKey(key);
        return Boolean.TRUE.equals(result);
    }
    /**
     * 存普通字符串。
     */
    public void set(String key, String value) {
        stringRedisTemplate.opsForValue().set(key, value);
    }

    /**
     * 存普通字符串，并设置过期时间。
     */
    public void set(String key, String value, long seconds) {
        stringRedisTemplate.opsForValue().set(
                key,
                value,
                Duration.ofSeconds(seconds)
        );
    }

    /**
     * 取普通字符串。
     */
    public String get(String key) {
        return stringRedisTemplate.opsForValue().get(key);
    }

    /**
     * 批量读取多个 key，减少往返次数（单次 RTT）。
     */
    public List<String> multiGet(List<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return List.of();
        }
        return stringRedisTemplate.opsForValue().multiGet(keys);
    }

    /**
     * 删除 key。
     */
    public void delete(String key) {
        stringRedisTemplate.delete(key);
    }

    /**
     * 存 Java 对象。
     *
     * 先把对象转成 JSON 字符串，再存 Redis。
     */
    public void setObject(String key, Object value, long seconds) {
        try {
            String json = objectMapper.writeValueAsString(value);
            set(key, json, seconds);
        } catch (Exception e) {
            throw new RuntimeException("Redis 对象序列化失败", e);
        }
    }

    /**
     * 取 Java 对象。
     *
     * 先从 Redis 取 JSON 字符串，
     * 再转回指定类型的 Java 对象。
     */
    public <T> T getObject(String key, Class<T> clazz) {
        try {
            String json = get(key);

            if (json == null || json.isBlank()) {
                return null;
            }

            return objectMapper.readValue(json, clazz);
        } catch (Exception e) {
            throw new RuntimeException("Redis 对象反序列化失败", e);
        }
    }
    public Long increment(String key) {
        return stringRedisTemplate.opsForValue().increment(key);
    }

    /**
     * 给 key 设置过期时间。
     */
    public void expire(String key, long seconds) {
        stringRedisTemplate.expire(key, Duration.ofSeconds(seconds));
    }
}