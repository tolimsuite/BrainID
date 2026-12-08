package cn.tolim.brainid.authentication.dingtalk.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("brainid.authentication.dingtalk")
public record DingTalkAuthenticationProperties(
        String clientId,
        String clientSecret,
        @DefaultValue("https://login.dingtalk.com/oauth2/auth") String authorizationEndpoint,
        @DefaultValue("openid") String scope,
        String corpId,
        @DefaultValue("10m") Duration stateTtl) {

    private static final Duration MAX_STATE_TTL = Duration.ofMinutes(30);

    public DingTalkAuthenticationProperties {
        requireNonBlank("clientId", clientId);
        requireNonBlank("clientSecret", clientSecret);
        requireNonBlank("authorizationEndpoint", authorizationEndpoint);
        requireNonBlank("scope", scope);
        corpId = corpId == null ? "" : corpId.strip();
        requireStateTtl(stateTtl);
    }

    private static void requireNonBlank(String name, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("brainid.authentication.dingtalk." + name + " must not be blank");
        }
    }

    private static void requireStateTtl(Duration stateTtl) {
        if (stateTtl == null
                || stateTtl.isZero()
                || stateTtl.isNegative()
                || stateTtl.toMillis() < 1
                || stateTtl.compareTo(MAX_STATE_TTL) > 0) {
            throw new IllegalArgumentException(
                    "brainid.authentication.dingtalk.stateTtl must be between 1ms and "
                            + MAX_STATE_TTL + " but was " + stateTtl);
        }
    }
}