package cn.tolim.brainid.sso.accounts;

import cn.tolim.brainid.communal.core.util.bean.ObjectTransformer;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import redis.clients.jedis.Jedis;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public class RedisDeviceAccountStore implements DeviceAccountStore {

    public static final String KEY_PREFIX = "brainid:accounts:";
    private static final int TTL_SECONDS = 30 * 24 * 60 * 60;

    private final RedisConnectionFactory connectionFactory;

    public RedisDeviceAccountStore(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public List<DeviceAccount> accounts(String deviceId) {
        try (Jedis jedis = connectionFactory.open()) {
            Map<String, String> values = jedis.hgetAll(key(deviceId));
            return values.values().stream()
                    .map(ObjectTransformer::<DeviceAccount>deserialize)
                    .toList();
        }
    }

    @Override
    public Optional<DeviceAccount> find(String deviceId, String sessionId) {
        try (Jedis jedis = connectionFactory.open()) {
            String value = jedis.hget(key(deviceId), sessionId);
            return value == null
                    ? Optional.empty()
                    : Optional.of(ObjectTransformer.<DeviceAccount>deserialize(value));
        }
    }

    @Override
    public void save(String deviceId, DeviceAccount account) {
        try (Jedis jedis = connectionFactory.open()) {
            String key = key(deviceId);
            jedis.hset(key, account.sessionId(), ObjectTransformer.serialize(account));
            jedis.expire(key, TTL_SECONDS);
        }
    }

    @Override
    public void remove(String deviceId, String sessionId) {
        try (Jedis jedis = connectionFactory.open()) {
            jedis.hdel(key(deviceId), sessionId);
        }
    }

    private String key(String deviceId) {
        return KEY_PREFIX + deviceId;
    }
}