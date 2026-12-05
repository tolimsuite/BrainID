package cn.tolim.brainid.platform.sdk.spring;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

@ConfigurationProperties(prefix = "brainid.platform")
public record BrainIdPlatformProperties(
        @DefaultValue("true") boolean enabled,
        String discoveryUri,
        String clientId,
        String clientSecret,
        String redirectUri,
        String postLogoutRedirectUri,
        @DefaultValue List<String> excludedPaths,
        @DefaultValue({"openid", "profile", "email"}) List<String> scopes) {

    public BrainIdPlatformProperties {
        excludedPaths = excludedPaths == null ? List.of() : List.copyOf(excludedPaths);
        scopes = scopes == null || scopes.isEmpty()
                ? List.of("openid", "profile", "email")
                : List.copyOf(scopes);
    }
}