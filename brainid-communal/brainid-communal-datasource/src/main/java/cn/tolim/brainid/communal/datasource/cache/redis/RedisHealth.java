package cn.tolim.brainid.communal.datasource.cache.redis;

public record RedisHealth(Status status, String endpoint, long latencyMillis, String error) {

    public enum Status {
        UP, DOWN
    }

    static RedisHealth up(String endpoint, long latencyMillis) {
        return new RedisHealth(Status.UP, endpoint, latencyMillis, null);
    }

    static RedisHealth down(String endpoint, long latencyMillis, String error) {
        return new RedisHealth(Status.DOWN, endpoint, latencyMillis, error);
    }
}
