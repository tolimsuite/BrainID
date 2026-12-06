package cn.tolim.brainid.communal.datasource.cache.redis;

public class RedisDefaultConfig {
    public static final String DEFAULT_ADDRESS = "localhost";
    public static final int DEFAULT_PORT = 6379;
    public static final int DEFAULT_DATABASE = 0;
    public static final int DEFAULT_MAX_ACTIVE = 5000;

    public static final int DEFAULT_MAX_IDLE = 5000;

    public static final int DEFAULT_MAX_WAIT_MILLIS = 10000;

    public static final int DEFAULT_TIMEOUT = 10000;

    public static final boolean DEFAULT_TEST_ON_BORROW = true;
    public static final long DEFAULT_LIFETIME = 600;
}
