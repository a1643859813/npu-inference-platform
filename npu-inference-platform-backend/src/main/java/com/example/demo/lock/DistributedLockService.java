package com.example.demo.lock;

import com.example.demo.exception.BusinessException;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Distributed lock utility backed by Redisson RLock with graceful fallback when disabled.
 */
@Service
public class DistributedLockService {

    private final RedissonClient redissonClient;

    public DistributedLockService(ObjectProvider<RedissonClient> redissonClientProvider) {
        this.redissonClient = redissonClientProvider.getIfAvailable();
    }

    public <T> T executeWithLock(String lockKey, long waitSeconds, long leaseSeconds, Supplier<T> action) {
        if (redissonClient == null) {
            return action.get();
        }
        RLock lock = redissonClient.getLock(lockKey);
        boolean acquired = false;
        try {
            acquired = lock.tryLock(waitSeconds, leaseSeconds, TimeUnit.SECONDS);
            if (!acquired) {
                throw new BusinessException("任务正在处理中，请勿重复操作");
            }
            return action.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("获取分布式锁被中断");
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    public void tryLockAndRun(String lockKey, long waitSeconds, long leaseSeconds, Runnable action) {
        executeWithLock(lockKey, waitSeconds, leaseSeconds, () -> {
            action.run();
            return null;
        });
    }
}
