package cn.tolim.brainid.communal.authentication.social.oauth;

import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthDefaultStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthRequest;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class AuthClient {

    private final Map<String, AuthConfig> configs;
    private final AuthStateCache stateCache;

    public AuthClient(Map<String, AuthConfig> configs) {
        this(configs, null);
    }

    public AuthClient(Map<String, AuthConfig> configs, AuthStateCache stateCache) {
        if (configs == null || configs.isEmpty()) {
            throw new AuthException("Platform configurations must not be empty");
        }
        Map<String, AuthConfig> snapshot = new HashMap<>();
        configs.forEach((source, config) -> {
            String key = normalizeSource(source);
            if (config == null) {
                throw new AuthException("Platform configuration must not be null: " + key);
            }
            if (snapshot.putIfAbsent(key, config) != null) {
                throw new AuthException("Duplicate platform configuration: " + key);
            }
        });
        this.configs = Map.copyOf(snapshot);
        this.stateCache = stateCache == null ? AuthDefaultStateCache.INSTANCE : stateCache;
    }

    private static String normalizeSource(String source) {
        if (StringUtils.isBlank(source)) {
            throw new AuthException("Platform source must not be blank");
        }
        return source.replace("_", "").toLowerCase(Locale.ROOT);
    }

    public AuthRequest getAuthRequest(String source) {
        String key = normalizeSource(source);
        AuthConfig config = configs.get(key);
        if (config == null) {
            throw new AuthException("No configuration for platform: " + key);
        }
        return AuthRequestBuilder.builder()
                .source(key)
                .authConfig(config)
                .authStateCache(stateCache)
                .build();
    }

    public String authorize(String source, String state) {
        return getAuthRequest(source).authorize(state);
    }

    public AuthResponse<AuthUser> login(String source, AuthCallback callback) {
        if (callback == null) {
            throw new AuthException("Authorization callback must not be null");
        }
        return getAuthRequest(source).login(callback);
    }

    public AuthResponse<AuthUser> login(String source, String code, String state) {
        return login(source, AuthCallback.builder().code(code).state(state).build());
    }
}
