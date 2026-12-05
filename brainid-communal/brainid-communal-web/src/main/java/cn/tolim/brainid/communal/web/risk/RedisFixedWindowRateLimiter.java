package cn.tolim.brainid.communal.web.risk;

import cn.tolim.brainid.communal.data.risk.RateLimiter;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import redis.clients.jedis.Jedis;

import java.util.List;

public class RedisFixedWindowRateLimiter implements RateLimiter {

    private static final String INCREMENT_SCRIPT = """
            local current = redis.call('INCRBY', KEYS[1], ARGV[2])
            if current == tonumber(ARGV[2]) then
                redis.call('EXPIRE', KEYS[1], ARGV[1])
            end
            return current
            """;

    private final RedisConnectionFactory connectionFactory;

    public RedisFixedWindowRateLimiter(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public long increment(String key, long amount, int windowSeconds) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount must not be negative but was " + amount);
        }
        try (Jedis jedis = connectionFactory.open()) {
            Object current = jedis.eval(INCREMENT_SCRIPT,
                    List.of(key),
                    List.of(Integer.toString(windowSeconds), Long.toString(amount)));
            return Long.parseLong(current.toString());
        }
    }
}