package cn.tolim.brainid.communal.security.adapter.jwt;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("brainid.security.adapter.jwt")
public record JwtAdapterProperties(String secretKey, @DefaultValue("login") String loginType) {

    public JwtAdapterProperties {
        requireNonBlank("secretKey", secretKey);
        requireNonBlank("loginType", loginType);
    }

    private static void requireNonBlank(String name, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("brainid.security.adapter.jwt." + name + " must not be blank");
        }
    }
}