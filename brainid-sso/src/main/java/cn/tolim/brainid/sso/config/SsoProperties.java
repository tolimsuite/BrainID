package cn.tolim.brainid.sso.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("brainid.sso")
public record SsoProperties(@DefaultValue LoginRateLimit loginRateLimit) {

    public record LoginRateLimit(@DefaultValue("30") int limit, @DefaultValue("1m") Duration window) {

        public LoginRateLimit {
            if (limit < 1) {
                throw new IllegalArgumentException(
                        "brainid.sso.login-rate-limit.limit must be at least 1 but was " + limit);
            }
            if (window == null || window.isZero() || window.isNegative() || window.toMillis() < 1) {
                throw new IllegalArgumentException(
                        "brainid.sso.login-rate-limit.window must be positive but was " + window);
            }
        }
    }
}