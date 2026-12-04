package cn.tolim.brainid.communal.authentication.otp.ratelimit;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import redis.clients.jedis.Jedis;

import java.util.List;

public class RedisOtpRateLimiter implements OtpRateLimiter {

    private static final String KEY_PREFIX = "brainid:otp:rate:";
    private static final String ACQUIRE_SCRIPT = """
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[1])
            end
            return current
            """;

    private final RedisConnectionFactory connectionFactory;

    public RedisOtpRateLimiter(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public boolean tryAcquire(String scope, String key, int maxAttempts, int windowSeconds) {
        try (Jedis jedis = connectionFactory.open()) {
            Object current = jedis.eval(ACQUIRE_SCRIPT,
                    List.of(KEY_PREFIX + scope + ":" + key),
                    List.of(Integer.toString(windowSeconds)));
            return Long.valueOf(current.toString()) <= maxAttempts;
        }
    }

    @Override
    public void reset(String scope, String key) {
        try (Jedis jedis = connectionFactory.open()) {
            jedis.del(KEY_PREFIX + scope + ":" + key);
        }
    }
}
