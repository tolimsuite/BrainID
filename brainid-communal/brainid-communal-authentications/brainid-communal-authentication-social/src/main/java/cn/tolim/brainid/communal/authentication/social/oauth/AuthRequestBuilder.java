package cn.tolim.brainid.communal.authentication.social.oauth;

import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthDefaultSource;
import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthResponseStatus;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthDingTalkRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthFeishuRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeChatOpenRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeComRequest;
import org.apache.commons.lang3.StringUtils;

import java.util.function.Function;

public class AuthRequestBuilder {

    private String source;
    private AuthConfig authConfig;
    private AuthStateCache authStateCache;

    private AuthRequestBuilder() {
    }

    public static AuthRequestBuilder builder() {
        return new AuthRequestBuilder();
    }

    public AuthRequestBuilder source(String source) {
        this.source = source;
        return this;
    }

    public AuthRequestBuilder authConfig(AuthConfig authConfig) {
        this.authConfig = authConfig;
        return this;
    }

    public AuthRequestBuilder authConfig(Function<String, AuthConfig> authConfig) {
        this.authConfig = authConfig.apply(this.source);
        return this;
    }

    public AuthRequestBuilder authStateCache(AuthStateCache authStateCache) {
        this.authStateCache = authStateCache;
        return this;
    }

    public AuthRequest build() {
        if (StringUtils.isBlank(source)) {
            throw new AuthException(AuthResponseStatus.NOT_IMPLEMENTED.getCode(),
                    "Missing source or authConfig");
        }
        AuthDefaultSource defaultSource = AuthDefaultSource.resolve(source);
        if (authConfig == null) {
            throw new AuthException(AuthResponseStatus.NOT_IMPLEMENTED.getCode(),
                    "Missing source or authConfig");
        }
        return switch (defaultSource) {
            case WECHAT_OPEN -> authStateCache == null
                    ? new AuthWeChatOpenRequest(authConfig)
                    : new AuthWeChatOpenRequest(authConfig, authStateCache);
            case DINGTALK -> authStateCache == null
                    ? new AuthDingTalkRequest(authConfig)
                    : new AuthDingTalkRequest(authConfig, authStateCache);
            case FEISHU -> authStateCache == null
                    ? new AuthFeishuRequest(authConfig)
                    : new AuthFeishuRequest(authConfig, authStateCache);
            case WECOM -> authStateCache == null
                    ? new AuthWeComRequest(authConfig)
                    : new AuthWeComRequest(authConfig, authStateCache);
        };
    }
}
