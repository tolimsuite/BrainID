package cn.tolim.brainid.core.token.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("brainid.token.jwt")
public record TokenProperties(
        String secretKey,
        @DefaultValue("login") String loginType,
        @DefaultValue("15m") Duration accessTokenTtl) {

    public TokenProperties {
        if (secretKey == null || secretKey.isBlank()) {
            throw new IllegalArgumentException("brainid.token.jwt.secret-key must not be blank");
        }
        if (loginType == null || loginType.isBlank()) {
            throw new IllegalArgumentException("brainid.token.jwt.login-type must not be blank");
        }
        if (accessTokenTtl == null || accessTokenTtl.toSeconds() < 1) {
            throw new IllegalArgumentException(
                    "brainid.token.jwt.access-token-ttl must be at least one second but was " + accessTokenTtl);
        }
    }
}