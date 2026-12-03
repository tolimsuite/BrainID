package cn.tolim.brainid.communal.authentication.core.jwt;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import redis.clients.jedis.Jedis;

import java.util.List;

public class RedisRefreshTokenRegistry implements RefreshTokenRegistry {

    private static final String KEY_PREFIX = "brainid:refresh:current:";
    private static final String ROTATE_SCRIPT = """
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                redis.call('SET', KEYS[1], ARGV[2], 'EX', ARGV[3])
                return 1
            end
            return 0
            """;

    private final RedisConnectionFactory connectionFactory;
    private final int validitySeconds;

    public RedisRefreshTokenRegistry(RedisConnectionFactory connectionFactory,
                                     int validitySeconds) {
        this.connectionFactory = connectionFactory;
        this.validitySeconds = Math.max(1, validitySeconds);
    }

    @Override
    public void register(String sessionId, String tokenId) {
        try (Jedis jedis = connectionFactory.open()) {
            jedis.setex(key(sessionId), validitySeconds, tokenId);
        }
    }

    @Override
    public boolean rotate(String sessionId, String currentTokenId, String nextTokenId) {
        try (Jedis jedis = connectionFactory.open()) {
            Object result = jedis.eval(
                    ROTATE_SCRIPT,
                    List.of(key(sessionId)),
                    List.of(currentTokenId, nextTokenId,
                            Integer.toString(validitySeconds)));
            return Long.valueOf(1L).equals(result);
        }
    }

    @Override
    public void revoke(String sessionId) {
        try (Jedis jedis = connectionFactory.open()) {
            jedis.del(key(sessionId));
        }
    }

    private String key(String sessionId) {
        return KEY_PREFIX + sessionId;
    }
}
