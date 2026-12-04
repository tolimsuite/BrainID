package cn.tolim.brainid.communal.authentication.otp.ratelimit;

public interface OtpRateLimiter {

    boolean tryAcquire(String scope, String key, int maxAttempts, int windowSeconds);

    void reset(String scope, String key);
}
