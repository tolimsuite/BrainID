package cn.tolim.brainid.communal.idempotent.store;

import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;

import java.util.concurrent.TimeUnit;

public class RedissonIdempotentStore extends IdempotentStore {

    private final RedissonClient redissonClient;

    public RedissonIdempotentStore(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    @Override
    public boolean tryAcquire(String key, long timeoutSeconds) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("idempotent key must not be blank");
        }
        if (timeoutSeconds <= 0) {
            throw new IllegalArgumentException("timeoutSeconds must be positive: " + timeoutSeconds);
        }
        RBucket<Object> bucket = redissonClient.getBucket(key);
        return bucket.trySet(Boolean.TRUE, timeoutSeconds, TimeUnit.SECONDS);
    }
}
