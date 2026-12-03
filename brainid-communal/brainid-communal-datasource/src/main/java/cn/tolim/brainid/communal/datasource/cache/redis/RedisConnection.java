package cn.tolim.brainid.communal.datasource.cache.redis;

import cn.tolim.brainid.communal.core.util.bean.ObjectTransformer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.Pipeline;

import java.io.Serializable;
import java.util.List;

public class RedisConnection {
    private static final Logger _logger = LoggerFactory.getLogger(RedisConnection.class);

    Jedis conn;
    RedisConnectionFactory connectionFactory;

    Pipeline pipeline;

    public RedisConnection() {

    }

    public RedisConnection(RedisConnectionFactory connectionFactory) {
        this.conn = connectionFactory.open();
        this.connectionFactory = connectionFactory;
    }

    public void set(String key, String value) {
        conn.set(key, value);
    }


    public void setObject(String key, Object value) {
        if (value instanceof Serializable) {
            set(key, ObjectTransformer.serialize((Serializable) value));
        } else {
            _logger.error("value must implements of Serializable .");
        }
    }

    public void setexObject(String key, int seconds, Object value) {
        if (value instanceof Serializable) {
            setex(key, seconds, ObjectTransformer.serialize((Serializable) value));
        } else {
            _logger.error("value must implements of Serializable .");
        }
    }

    public void setex(String key, long seconds, String value) {
        _logger.trace("setex key {} ...", key);
        if (seconds == 0) {
            conn.setex(key, RedisDefaultConfig.DEFAULT_LIFETIME, value);
        } else {
            conn.setex(key, seconds, value);
        }
        _logger.trace("setex successful .");
    }


    public String get(String key) {
        _logger.trace("get key {} ...", key);
        String value = null;
        if (key != null) {
            value = conn.get(key);
        }
        return value;
    }

    public <T> T getObject(String key) {
        String value = null;
        if (key != null) {
            value = get(key);
            if (value != null) {
                return ObjectTransformer.deserialize(value);
            }
        }
        return null;
    }

    public void expire(String key, long seconds) {
        _logger.trace("expire key {} , {}", key, seconds);
        conn.expire(key, seconds);
    }

    public void delete(String key) {
        _logger.trace("del key {}", key);
        conn.del(key);
    }

    public void rPush(String key, Serializable object) {
        conn.rpush(key, ObjectTransformer.serialize(object));
    }

    public long lRem(String key, int count, String value) {
        return conn.lrem(key, count, value);
    }


    public List<String> lRange(String key, int start, int end) {
        return conn.lrange(key, start, end);
    }

    public void openPipeline() {
        this.pipeline = conn.pipelined();
    }

    public List<Object> closePipeline() {
        return pipeline.syncAndReturnAll();
    }

    public void close() {
        if (conn != null) {
            connectionFactory.close(conn);
        }
    }

    public Jedis getConn() {
        return conn;
    }

    public void setConn(Jedis conn) {
        this.conn = conn;
    }

    public Pipeline getPipeline() {
        return pipeline;
    }


}
