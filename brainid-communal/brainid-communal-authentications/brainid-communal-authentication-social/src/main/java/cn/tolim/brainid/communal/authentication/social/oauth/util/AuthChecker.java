package cn.tolim.brainid.communal.authentication.social.oauth.util;

import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthSource;
import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthResponseStatus;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import org.apache.commons.lang3.StringUtils;

public final class AuthChecker {

    private AuthChecker() {
    }

    public static boolean isSupportedAuth(AuthConfig config, AuthSource source) {
        return StringUtils.isNotEmpty(config.getClientId())
                && StringUtils.isNotEmpty(config.getClientSecret());
    }

    public static void checkConfig(AuthConfig config, AuthSource source) {
        if (config.isIgnoreCheckRedirectUri()) {
            return;
        }
        String redirectUri = config.getRedirectUri();
        if (StringUtils.isEmpty(redirectUri)) {
            throw new AuthException(AuthResponseStatus.ILLEGAL_REDIRECT_URI, source);
        }
        if (!GlobalAuthUtils.isHttpProtocol(redirectUri) && !GlobalAuthUtils.isHttpsProtocol(redirectUri)) {
            throw new AuthException(AuthResponseStatus.ILLEGAL_REDIRECT_URI, source);
        }
    }

    public static void checkCode(AuthSource source, AuthCallback callback) {
        if (StringUtils.isEmpty(callback.getCode())) {
            throw new AuthException(AuthResponseStatus.ILLEGAL_CODE, source);
        }
    }

    public static void checkState(String state, AuthSource source, AuthStateCache authStateCache) {
        if (StringUtils.isEmpty(state) || !authStateCache.containsKey(state)) {
            throw new AuthException(AuthResponseStatus.ILLEGAL_STATUS, source);
        }
    }
}
