package cn.tolim.brainid.communal.data.risk;

public interface RateLimiter {

    long increment(String key, long amount, int windowSeconds);
}