package cn.tolim.brainid.communal.datasource.cache.redis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import redis.clients.jedis.JedisSentinelPool;
import redis.clients.jedis.util.Pool;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public class RedisConnectionFactory {
    public enum Mode {
        STANDALONE, SENTINEL
    }

    private static final Logger _logger = LoggerFactory.getLogger(RedisConnectionFactory.class);

    JedisPoolConfig poolConfig;

    private Pool<Jedis> jedisPool = null;

    private String hostName;
    private int port;
    private int database;
    private String password;
    private String sentinelMaster;
    private Set<String> sentinelNodes = Set.of();
    private int timeOut;

    public RedisConnectionFactory() {

    }

    public synchronized void initPool() {
        if (jedisPool == null) {
            validateSentinelConfiguration();
            _logger.debug("init Jedis Pool for {} .", describeEndpoint());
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
                jedisPool = getMode() == Mode.SENTINEL ? createSentinelPool() : createStandalonePool();
                _logger.debug("init Jedis Pool successful .");
            } catch (RuntimeException e) {
                throw new IllegalStateException(
                        "Failed to initialize Redis pool for " + describeEndpoint(), e);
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

    public Mode getMode() {
        return sentinelMaster != null && !sentinelMaster.isBlank() ? Mode.SENTINEL : Mode.STANDALONE;
    }

    public String describeEndpoint() {
        if (getMode() == Mode.SENTINEL) {
            return "sentinel " + sentinelMaster + " " + sentinelNodes;
        }
        String effectiveHost =
                hostName == null || hostName.isBlank() ? RedisDefaultConfig.DEFAULT_ADDRESS : hostName;
        int effectivePort = port == 0 ? RedisDefaultConfig.DEFAULT_PORT : port;
        return effectiveHost + ":" + effectivePort + "/" + database;
    }

    private void validateSentinelConfiguration() {
        boolean masterMissing = sentinelMaster == null || sentinelMaster.isBlank();
        if (masterMissing != sentinelNodes.isEmpty()) {
            throw new IllegalStateException("Redis sentinel configuration requires both master and nodes but got master '"
                    + sentinelMaster + "' and nodes " + sentinelNodes);
        }
    }

    private JedisPool createStandalonePool() {
        return new JedisPool(poolConfig, hostName, port, timeOut, password, database);
    }

    private JedisSentinelPool createSentinelPool() {
        // JedisSentinelPool is deprecated in Jedis 8 but still shares the open()/close() pool contract used here.
        return new JedisSentinelPool(sentinelMaster, sentinelNodes, poolConfig, timeOut, password, database);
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

    public int getDatabase() {
        return database;
    }

    public void setDatabase(int database) {
        this.database = database;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getSentinelMaster() {
        return sentinelMaster;
    }

    public void setSentinelMaster(String sentinelMaster) {
        this.sentinelMaster = sentinelMaster;
    }

    public Set<String> getSentinelNodes() {
        return sentinelNodes;
    }

    public void setSentinelNodes(Collection<String> sentinelNodes) {
        this.sentinelNodes = sentinelNodes == null
                ? Set.of()
                : Collections.unmodifiableSet(new LinkedHashSet<>(sentinelNodes));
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
