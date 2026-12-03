package cn.tolim.brainid.communal.datasource.cache.redis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;

public class RedisConnectionFactory {
    private static final Logger _logger = LoggerFactory.getLogger(RedisConnectionFactory.class);

    JedisPoolConfig poolConfig;

    private JedisPool jedisPool = null;

    private String hostName;
    private int port;
    private String password;
    private int timeOut;

    public RedisConnectionFactory() {

    }

    public synchronized void initPool() {
        if (jedisPool == null) {
            _logger.debug("init Jedis Pool .");
            try {
                if (this.hostName == null || "".equals(hostName)) {
                    hostName = RedisDefaultConfig.DEFAULT_ADDRESS;
                }
                if (port == 0) {
                    port = RedisDefaultConfig.DEFAULT_PORT;
                }
                if (timeOut == 0) {
                    timeOut = RedisDefaultConfig.DEFAULT_TIMEOUT;
                }

                if (this.password == null || "".equals(this.password)) {
                    this.password = null;
                }
                jedisPool = new JedisPool(poolConfig, hostName, port, timeOut, password);
                _logger.debug("init Jedis Pool successful .");
            } catch (RuntimeException e) {
                throw new IllegalStateException(
                        "Failed to initialize Redis pool for " + hostName + ":" + port, e);
            }
        }
    }

    public synchronized RedisConnection getConnection() {
        initPool();
        _logger.trace("get connection .");
        RedisConnection redisConnection = new RedisConnection(this);
        _logger.trace("return connection .");
        return redisConnection;
    }

    public Jedis open() {
        initPool();
        _logger.trace("get jedisPool Resource ...");
        Jedis jedis = jedisPool.getResource();
        _logger.trace("return jedisPool Resource .");
        return jedis;

    }

    public void close(Jedis conn) {
        _logger.trace("close conn .");
        conn.close();
        _logger.trace("closed conn .");
    }


    public String getHostName() {
        return hostName;
    }

    public void setHostName(String hostName) {
        this.hostName = hostName;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getTimeOut() {
        return timeOut;
    }

    public void setTimeOut(int timeOut) {
        this.timeOut = timeOut;
    }

    public JedisPoolConfig getPoolConfig() {
        return poolConfig;
    }

    public void setPoolConfig(JedisPoolConfig poolConfig) {
        this.poolConfig = poolConfig;
    }

}
