package cn.tolim.brainid.communal.datasource.cache.redis;

import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisException;

public class RedisHealthProbe {
    private final RedisConnectionFactory connectionFactory;

    public RedisHealthProbe(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    public RedisHealth check() {
        long startedAt = System.nanoTime();
        String endpoint = connectionFactory.describeEndpoint();
        try (Jedis jedis = connectionFactory.open()) {
            jedis.ping();
            return RedisHealth.up(endpoint, elapsedMillis(startedAt));
        } catch (JedisException | IllegalStateException e) {
            // A health check reports Redis failures and pool initialization failures as DOWN.
            return RedisHealth.down(endpoint, elapsedMillis(startedAt), e.getMessage());
        }
    }

    private static long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }
}
