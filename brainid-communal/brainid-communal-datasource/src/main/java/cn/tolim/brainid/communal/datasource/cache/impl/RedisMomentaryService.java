package cn.tolim.brainid.communal.datasource.cache.impl;

import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


public class RedisMomentaryService implements MomentaryService {
    public static final String PREFIX = "brainid:momentary:";
    private static final Logger _logger = LoggerFactory.getLogger(RedisMomentaryService.class);
    protected int validitySeconds = 60 * 5;
    RedisConnectionFactory connectionFactory;

    public RedisMomentaryService(
            RedisConnectionFactory connectionFactory) {
        super();
        this.connectionFactory = connectionFactory;
    }

    public RedisMomentaryService() {

    }

    public void setConnectionFactory(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public void put(String sessionId, String name, Object value) {
        RedisConnection conn = connectionFactory.getConnection();
        String sessionKey = getSessionKey(sessionId, name);
        conn.setexObject(sessionKey, validitySeconds, value);
        _logger.trace("key {}, validitySeconds {}, value {}", sessionKey, validitySeconds, value);
        conn.close();
    }

    @Override
    public Object get(String sessionId, String name) {
        RedisConnection conn = connectionFactory.getConnection();
        String sessionKey = getSessionKey(sessionId, name);
        Object value = conn.getObject(sessionKey);
        _logger.trace("key {}, value {}", sessionKey, value);
        conn.close();
        return value;
    }

    @Override
    public Object remove(String sessionId, String name) {
        RedisConnection conn = connectionFactory.getConnection();
        String sessionKey = getSessionKey(sessionId, name);
        Object value = conn.getObject(sessionKey);
        conn.delete(getSessionKey(sessionId, name));
        conn.close();
        _logger.trace("key {}, value {}", sessionKey, value);
        return value;
    }

    private String getSessionKey(String sessionId, String name) {
        return PREFIX + sessionId + ":" + name;
    }

}
