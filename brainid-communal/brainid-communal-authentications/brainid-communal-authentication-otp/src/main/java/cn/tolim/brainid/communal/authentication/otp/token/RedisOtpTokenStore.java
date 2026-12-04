package cn.tolim.brainid.communal.authentication.otp.token;

import cn.tolim.brainid.communal.authentication.otp.OneTimePassword;
import cn.tolim.brainid.communal.core.constant.web.ConstsTimeInterval;
import cn.tolim.brainid.communal.core.util.bean.ObjectTransformer;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;

import java.util.List;

public class RedisOtpTokenStore extends AbstractOtpTokenStore {
    private static final Logger logger = LoggerFactory.getLogger(RedisOtpTokenStore.class);

    public static final String PREFIX = "brainid:otp:";
    private static final String CODE_PREFIX = PREFIX + "code:";
    private static final String ATTEMPT_PREFIX = PREFIX + "attempt:";
    private static final String CONSUME_SCRIPT = """
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                redis.call('DEL', KEYS[1])
                return 1
            end
            return 0
            """;

    protected int validitySeconds = ConstsTimeInterval.ONE_MINUTE * 5;
    RedisConnectionFactory connectionFactory;

    public RedisOtpTokenStore(RedisConnectionFactory connectionFactory) {
        super();
        this.connectionFactory = connectionFactory;
    }

    @Override
    public void store(UserInfo userInfo, String token, String receiver, String type) {
        OneTimePassword otp = createOtp(userInfo, token, receiver, type);
        try (Jedis jedis = connectionFactory.open()) {
            jedis.setex(redisCodeKey(userInfo, type), (long) validitySeconds,
                    ObjectTransformer.serialize(otp));
            // A freshly issued code must not inherit the failure counter of a previous code.
            jedis.del(redisAttemptKey(userInfo, type));
        }
    }

    @Override
    public boolean validate(UserInfo userInfo, String token, String type, int interval) {
        String codeKey = redisCodeKey(userInfo, type);
        String attemptKey = redisAttemptKey(userInfo, type);
        try (Jedis jedis = connectionFactory.open()) {
            if (isLocked(jedis, attemptKey)) {
                logger.debug("otp for {} is locked after {} failed attempts", type, MAX_ATTEMPTS);
                jedis.del(codeKey);
                return false;
            }
            // Validity is enforced by the key TTL, so the interval argument is not used here.
            String stored = jedis.get(codeKey);
            OneTimePassword otp = deserialize(stored);
            if (otp == null || !matches(otp.getToken(), token)) {
                recordFailure(jedis, codeKey, attemptKey);
                return false;
            }
            Object consumed = jedis.eval(CONSUME_SCRIPT, List.of(codeKey), List.of(stored));
            if (Long.valueOf(1L).equals(consumed)) {
                jedis.del(attemptKey);
                return true;
            }
            recordFailure(jedis, codeKey, attemptKey);
            return false;
        }
    }

    @Override
    public void invalidateAll(UserInfo userInfo) {
        try (Jedis jedis = connectionFactory.open()) {
            for (String type : KNOWN_TYPES) {
                jedis.del(redisCodeKey(userInfo, type));
                jedis.del(redisAttemptKey(userInfo, type));
            }
        }
    }

    private boolean isLocked(Jedis jedis, String attemptKey) {
        String attempts = jedis.get(attemptKey);
        if (attempts == null) {
            return false;
        }
        try {
            return Integer.parseInt(attempts) >= MAX_ATTEMPTS;
        } catch (NumberFormatException exception) {
            jedis.del(attemptKey);
            return false;
        }
    }

    private void recordFailure(Jedis jedis, String codeKey, String attemptKey) {
        long failures = jedis.incr(attemptKey);
        if (failures == 1) {
            jedis.expire(attemptKey, ATTEMPT_WINDOW_SECONDS);
        }
        logger.debug("otp validation failed {} time(s)", failures);
        if (failures >= MAX_ATTEMPTS) {
            jedis.del(codeKey);
        }
    }

    private OneTimePassword deserialize(String stored) {
        if (stored == null) {
            return null;
        }
        Object value = ObjectTransformer.deserialize(stored);
        return value instanceof OneTimePassword otp ? otp : null;
    }

    private String redisCodeKey(UserInfo userInfo, String type) {
        return CODE_PREFIX + super.codeKey(userInfo, type);
    }

    private String redisAttemptKey(UserInfo userInfo, String type) {
        return ATTEMPT_PREFIX + super.codeKey(userInfo, type);
    }
}
