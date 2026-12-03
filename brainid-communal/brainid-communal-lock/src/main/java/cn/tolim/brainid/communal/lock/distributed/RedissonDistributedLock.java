package cn.tolim.brainid.communal.lock.distributed;

import cn.tolim.brainid.communal.lock.config.LockProperties;
import cn.tolim.brainid.communal.lock.contract.DistributedLock;
import cn.tolim.brainid.communal.lock.contract.LockAcquisitionException;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public class RedissonDistributedLock implements DistributedLock {

    private final RedissonClient redissonClient;
    private final String keyPrefix;

    public RedissonDistributedLock(RedissonClient redissonClient, LockProperties properties) {
        if (properties.getKeyPrefix() == null || properties.getKeyPrefix().isBlank()) {
            throw new IllegalArgumentException("brainid.lock.key-prefix must not be blank");
        }
        this.redissonClient = redissonClient;
        this.keyPrefix = properties.getKeyPrefix();
    }

    @Override
    public boolean tryLock(String key, long waitMs, long leaseMs) {
        String lockKey = lockKey(key, waitMs, leaseMs);
        RLock lock = redissonClient.getLock(lockKey);
        try {
            return lock.tryLock(waitMs, leaseMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new LockAcquisitionException("Interrupted while acquiring lock '" + lockKey + "'", exception);
        }
    }

    @Override
    public void unlock(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("lock key must not be blank");
        }
        RLock lock = redissonClient.getLock(keyPrefix + key);
        if (lock.isHeldByCurrentThread()) {
            lock.unlock();
        }
    }

    @Override
    public <T> T executeWithLock(String key, long waitMs, long leaseMs, Supplier<T> action) {
        if (!tryLock(key, waitMs, leaseMs)) {
            throw new LockAcquisitionException(
                    "Failed to acquire lock '" + keyPrefix + key + "' within " + waitMs + " ms");
        }
        try {
            return action.get();
        } finally {
            unlock(key);
        }
    }

    private String lockKey(String key, long waitMs, long leaseMs) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("lock key must not be blank");
        }
        if (waitMs < 0) {
            throw new IllegalArgumentException("waitMs must not be negative: " + waitMs);
        }
        if (leaseMs <= 0) {
            throw new IllegalArgumentException("leaseMs must be positive: " + leaseMs);
        }
        return keyPrefix + key;
    }
}
