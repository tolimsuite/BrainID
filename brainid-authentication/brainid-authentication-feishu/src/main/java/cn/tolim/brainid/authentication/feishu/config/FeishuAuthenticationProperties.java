package cn.tolim.brainid.authentication.feishu.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.authentication.feishu")
public record FeishuAuthenticationProperties(
        String appId,
        String appSecret,
        @DefaultValue(DEFAULT_AUTHORIZATION_ENDPOINT) String authorizationEndpoint,
        String scope,
        @DefaultValue("10m") Duration stateTtl) {

    public static final String DEFAULT_AUTHORIZATION_ENDPOINT =
            "https://accounts.feishu.cn/open-apis/authen/v1/authorize";

    private static final Duration MAX_STATE_TTL = Duration.ofMinutes(30);

    public FeishuAuthenticationProperties {
        requireText(appId, "appId");
        requireText(appSecret, "appSecret");
        requireText(authorizationEndpoint, "authorizationEndpoint");
        scope = scope == null ? "" : scope.strip();
        requireStateTtl(stateTtl);
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    private static void requireStateTtl(Duration stateTtl) {
        if (stateTtl == null
                || stateTtl.isZero()
                || stateTtl.isNegative()
                || stateTtl.toMillis() < 1
                || stateTtl.compareTo(MAX_STATE_TTL) > 0) {
            throw new IllegalArgumentException(
                    "stateTtl must be between 1ms and " + MAX_STATE_TTL + " but was " + stateTtl);
        }
    }
}