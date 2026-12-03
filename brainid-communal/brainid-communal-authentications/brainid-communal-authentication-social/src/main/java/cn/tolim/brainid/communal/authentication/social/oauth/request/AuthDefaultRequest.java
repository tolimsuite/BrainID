package cn.tolim.brainid.communal.authentication.social.oauth.request;

import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthDefaultStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthSource;
import cn.tolim.brainid.communal.authentication.social.oauth.constant.Keys;
import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthResponseStatus;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.http.HttpHeader;
import cn.tolim.brainid.communal.authentication.social.oauth.http.HttpUrlEncoding;
import cn.tolim.brainid.communal.authentication.social.oauth.http.UnifiedHttpClient;
import cn.tolim.brainid.communal.authentication.social.oauth.http.UrlBuilder;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthToken;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import cn.tolim.brainid.communal.authentication.social.oauth.util.AuthChecker;
import cn.tolim.brainid.communal.authentication.social.oauth.util.JsonNodeUtils;
import cn.tolim.brainid.communal.authentication.social.oauth.util.OAuthJsonCodec;
import cn.tolim.brainid.communal.authentication.social.oauth.util.UuidUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class AuthDefaultRequest implements AuthRequest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthDefaultRequest.class);

    protected AuthConfig config;
    protected AuthSource source;
    protected AuthStateCache authStateCache;

    protected AuthDefaultRequest(AuthConfig config, AuthSource source) {
        this(config, source, AuthDefaultStateCache.INSTANCE);
    }

    protected AuthDefaultRequest(AuthConfig config, AuthSource source, AuthStateCache authStateCache) {
        this.config = config;
        this.source = source;
        this.authStateCache = authStateCache;
        if (!AuthChecker.isSupportedAuth(config, source)) {
            throw new AuthException(AuthResponseStatus.PARAMETER_INCOMPLETE, source);
        }
        checkConfig(config);
    }

    protected JsonNode toNode(String json) {
        return OAuthJsonCodec.toNode(json);
    }

    protected JsonNode getObjectNode(JsonNode jsonNode, String key) {
        return JsonNodeUtils.findObjectNode(jsonNode, key);
    }

    protected JsonNode getArrayNode(JsonNode jsonNode, String key) {
        return JsonNodeUtils.findArrayNode(jsonNode, key);
    }

    protected JsonNode getDataNode(JsonNode jsonNode) {
        return getObjectNode(jsonNode, Keys.RESPONSE_FIELDS.DATA);
    }

    protected String getStringValue(JsonNode jsonNode, String key) {
        return JsonNodeUtils.findStringValue(jsonNode, key);
    }

    protected boolean getBooleanValue(JsonNode jsonNode, String key) {
        return JsonNodeUtils.findBooleanValue(jsonNode, key);
    }

    protected int getIntValue(JsonNode jsonNode, String key) {
        return JsonNodeUtils.findIntValue(jsonNode, key);
    }

    protected long getLongValue(JsonNode jsonNode, String key) {
        return JsonNodeUtils.findLongValue(jsonNode, key);
    }

    protected boolean containsKey(JsonNode jsonNode, String key) {
        return JsonNodeUtils.containsKey(jsonNode, key);
    }

    protected void validateResponse(JsonNode jsonNode) {
        if (containsKey(jsonNode, Keys.RESPONSE_FIELDS.ERROR)) {
            throw new AuthException(getStringValue(jsonNode, Keys.RESPONSE_FIELDS.ERROR_DESCRIPTION));
        }
    }

    protected Map<String, String> authorizationCodeRequestParams(AuthCallback authCallback) {
        Map<String, String> params = new HashMap<>();
        params.put(Keys.OAUTH2.CODE, authCallback.getCode());
        params.put(Keys.OAUTH2.CLIENT_ID, config.getClientId());
        params.put(Keys.OAUTH2.CLIENT_SECRET, config.getClientSecret());
        params.put(Keys.OAUTH2.GRANT_TYPE, Keys.OAUTH2.GRANT_TYPES.AUTHORIZATION_CODE);
        params.put(Keys.OAUTH2.REDIRECT_URI, config.getRedirectUri());
        return params;
    }

    @Override
    public AuthResponse<AuthUser> login(AuthCallback authCallback) {
        try {
            checkCode(authCallback);
            if (!config.isIgnoreCheckState()) {
                AuthChecker.checkState(authCallback.getState(), source, authStateCache);
            }
            AuthToken authToken = getAccessToken(authCallback);
            AuthUser user = getUserInfo(authToken);
            return AuthResponse.<AuthUser>builder()
                    .code(AuthResponseStatus.SUCCESS.getCode())
                    .data(user)
                    .build();
        } catch (RuntimeException e) {
            LOGGER.error("OAuth login failed for provider {}", source.getName(), e);
            return responseError(e);
        }
    }

    protected void checkCode(AuthCallback authCallback) {
        AuthChecker.checkCode(source, authCallback);
    }

    AuthResponse<AuthUser> responseError(RuntimeException e) {
        int errorCode = AuthResponseStatus.FAILURE.getCode();
        String errorMsg = e.getMessage();
        if (e instanceof AuthException authException) {
            errorCode = authException.getErrorCode();
            if (StringUtils.isNotEmpty(authException.getErrorMsg())) {
                errorMsg = authException.getErrorMsg();
            }
        }
        return AuthResponse.<AuthUser>builder().code(errorCode).msg(errorMsg).build();
    }

    @Override
    public String authorize(String state) {
        return UrlBuilder.fromBaseUrl(source.authorize())
                .queryParam(Keys.OAUTH2.RESPONSE_TYPE, Keys.OAUTH2.CODE)
                .queryParam(Keys.OAUTH2.CLIENT_ID, config.getClientId())
                .queryParam(Keys.OAUTH2.REDIRECT_URI, config.getRedirectUri())
                .queryParam(Keys.OAUTH2.STATE, getRealState(state))
                .build();
    }

    protected String accessTokenUrl(String code) {
        return UrlBuilder.fromBaseUrl(source.accessToken())
                .queryParam(Keys.OAUTH2.CODE, code)
                .queryParam(Keys.OAUTH2.CLIENT_ID, config.getClientId())
                .queryParam(Keys.OAUTH2.CLIENT_SECRET, config.getClientSecret())
                .queryParam(Keys.OAUTH2.GRANT_TYPE, Keys.OAUTH2.GRANT_TYPES.AUTHORIZATION_CODE)
                .queryParam(Keys.OAUTH2.REDIRECT_URI, config.getRedirectUri())
                .build();
    }

    protected String refreshTokenUrl(String refreshToken) {
        return UrlBuilder.fromBaseUrl(source.refresh())
                .queryParam(Keys.OAUTH2.CLIENT_ID, config.getClientId())
                .queryParam(Keys.OAUTH2.CLIENT_SECRET, config.getClientSecret())
                .queryParam(Keys.OAUTH2.REFRESH_TOKEN, refreshToken)
                .queryParam(Keys.OAUTH2.GRANT_TYPE, Keys.OAUTH2.REFRESH_TOKEN)
                .queryParam(Keys.OAUTH2.REDIRECT_URI, config.getRedirectUri())
                .build();
    }

    protected String userInfoUrl(AuthToken authToken) {
        return UrlBuilder.fromBaseUrl(source.userInfo())
                .queryParam(Keys.OAUTH2.ACCESS_TOKEN, authToken.getAccessToken())
                .build();
    }

    protected String revokeUrl(AuthToken authToken) {
        return UrlBuilder.fromBaseUrl(source.revoke())
                .queryParam(Keys.OAUTH2.ACCESS_TOKEN, authToken.getAccessToken())
                .build();
    }

    protected String getRealState(String state) {
        if (StringUtils.isEmpty(state)) {
            state = UuidUtils.getUUID();
        }
        authStateCache.cache(state, state);
        return state;
    }

    protected String doPostAuthorizationCode(String code) {
        return UnifiedHttpClient.getAdapter().post(accessTokenUrl(code)).getBody();
    }

    protected String doPostAuthorizationCode(String code, HttpHeader header) {
        return UnifiedHttpClient.getAdapter().post(accessTokenUrl(code), null, header).getBody();
    }

    protected String doPostRefreshToken(String refreshToken) {
        return UnifiedHttpClient.getAdapter().post(refreshTokenUrl(refreshToken)).getBody();
    }

    protected String doPostRefreshToken(String refreshToken, HttpHeader header) {
        return UnifiedHttpClient.getAdapter().post(refreshTokenUrl(refreshToken), null, header).getBody();
    }

    protected String doGetAuthorizationCode(String code) {
        return UnifiedHttpClient.getAdapter().get(accessTokenUrl(code)).getBody();
    }

    protected String doGetAuthorizationCode(String code, HttpHeader header) {
        return UnifiedHttpClient.getAdapter().get(accessTokenUrl(code), null, header, false).getBody();
    }

    protected String doPostUserInfo(AuthToken authToken) {
        return UnifiedHttpClient.getAdapter().post(userInfoUrl(authToken)).getBody();
    }

    protected String doGetUserInfo(AuthToken authToken) {
        return UnifiedHttpClient.getAdapter().get(userInfoUrl(authToken)).getBody();
    }

    protected String doGetUserInfo(AuthToken authToken, HttpHeader header) {
        return UnifiedHttpClient.getAdapter().get(userInfoUrl(authToken), null, header, false).getBody();
    }

    protected String doPostRevoke(AuthToken authToken) {
        return UnifiedHttpClient.getAdapter().post(revokeUrl(authToken)).getBody();
    }

    protected String doGetRevoke(AuthToken authToken) {
        return UnifiedHttpClient.getAdapter().get(revokeUrl(authToken)).getBody();
    }

    protected String getScopes(String separator, boolean encode, List<String> defaultScopes) {
        List<String> scopes = config.getScopes();
        if (scopes == null || scopes.isEmpty()) {
            if (defaultScopes == null || defaultScopes.isEmpty()) {
                return "";
            }
            scopes = defaultScopes;
        }
        String scopeSeparator = separator == null ? " " : separator;
        String scopeString = String.join(scopeSeparator, scopes);
        return encode ? HttpUrlEncoding.encode(scopeString) : scopeString;
    }

    protected void checkConfig(AuthConfig config) {
        AuthChecker.checkConfig(config, source);
    }
}
