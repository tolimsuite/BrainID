package cn.tolim.brainid.communal.authentication.social.oauth.request;

import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthDefaultSource;
import cn.tolim.brainid.communal.authentication.social.oauth.constant.Keys;
import cn.tolim.brainid.communal.authentication.social.oauth.constant.MediaType;
import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthResponseStatus;
import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthUserGender;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.http.HttpHeader;
import cn.tolim.brainid.communal.authentication.social.oauth.http.UnifiedHttpClient;
import cn.tolim.brainid.communal.authentication.social.oauth.http.UrlBuilder;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthToken;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import cn.tolim.brainid.communal.authentication.social.oauth.util.AccessTokenUtils;
import cn.tolim.brainid.communal.authentication.social.oauth.util.GlobalAuthUtils;
import cn.tolim.brainid.communal.authentication.social.oauth.util.OAuthJsonCodec;
import org.apache.commons.lang3.StringUtils;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.Map;

public class AuthFeishuRequest extends AuthDefaultRequest {

    private static final String APP_ACCESS_TOKEN_URL =
            "https://open.feishu.cn/open-apis/auth/v3/app_access_token/internal/";
    private static final String APP_ACCESS_TOKEN = "app_access_token";

    public AuthFeishuRequest(AuthConfig config) {
        super(config, AuthDefaultSource.FEISHU);
    }

    public AuthFeishuRequest(AuthConfig config, AuthStateCache authStateCache) {
        super(config, AuthDefaultSource.FEISHU, authStateCache);
    }

    private String getAppAccessToken() {
        String cacheKey = source.getName().concat(":app_access_token:").concat(config.getClientId());
        String cachedToken = authStateCache.get(cacheKey);
        if (StringUtils.isNotEmpty(cachedToken)) {
            return cachedToken;
        }

        Map<String, String> params = new HashMap<>();
        params.put(Keys.OAUTH2.APP_ID, config.getClientId());
        params.put("app_secret", config.getClientSecret());
        String response = UnifiedHttpClient.getAdapter()
                .post(APP_ACCESS_TOKEN_URL, OAuthJsonCodec.toJson(params),
                        new HttpHeader().add("Content-Type", MediaType.APPLICATION_JSON))
                .getBody();
        JsonNode accessTokenObject = toNode(response);
        checkResponse(accessTokenObject);
        String appAccessToken = getStringValue(accessTokenObject, APP_ACCESS_TOKEN);
        authStateCache.cache(cacheKey, appAccessToken);
        return appAccessToken;
    }

    @Override
    public AuthToken getAccessToken(AuthCallback authCallback) {
        Map<String, String> params = new HashMap<>();
        params.put(APP_ACCESS_TOKEN, getAppAccessToken());
        params.put(Keys.OAUTH2.GRANT_TYPE, Keys.OAUTH2.GRANT_TYPES.AUTHORIZATION_CODE);
        params.put(Keys.OAUTH2.CLIENT_ID, config.getClientId());
        params.put(Keys.OAUTH2.CLIENT_SECRET, config.getClientSecret());
        params.put(Keys.OAUTH2.REDIRECT_URI, config.getRedirectUri());
        params.put(Keys.OAUTH2.CODE, authCallback.getCode());
        return getToken(params, source.accessToken());
    }

    @Override
    public AuthUser getUserInfo(AuthToken authToken) {
        String response = UnifiedHttpClient.getAdapter()
                .get(source.userInfo(), null, new HttpHeader()
                        .add("Content-Type", MediaType.APPLICATION_JSON)
                        .add("Authorization", AccessTokenUtils.bearer(authToken.getAccessToken())), false)
                .getBody();
        JsonNode userInfoObject = toNode(response);
        checkResponse(userInfoObject);

        return AuthUser.builder()
                .rawUserInfo(userInfoObject)
                .uuid(getStringValue(userInfoObject, Keys.USERINFO.UNION_ID))
                .username(getStringValue(userInfoObject, Keys.USERINFO.NAME))
                .nickname(getStringValue(userInfoObject, Keys.USERINFO.NAME))
                .avatar(getStringValue(userInfoObject, Keys.USERINFO.AVATAR_URL))
                .email(getStringValue(userInfoObject, Keys.USERINFO.EMAIL))
                .gender(AuthUserGender.UNKNOWN)
                .token(authToken)
                .source(source.toString())
                .build();
    }

    @Override
    public AuthResponse<AuthToken> refresh(AuthToken authToken) {
        Map<String, String> params = new HashMap<>();
        params.put(APP_ACCESS_TOKEN, getAppAccessToken());
        params.put(Keys.OAUTH2.GRANT_TYPE, Keys.OAUTH2.REFRESH_TOKEN);
        params.put(Keys.OAUTH2.REFRESH_TOKEN, authToken.getRefreshToken());
        return AuthResponse.<AuthToken>builder()
                .code(AuthResponseStatus.SUCCESS.getCode())
                .data(getToken(params, source.refresh()))
                .build();
    }

    private AuthToken getToken(Map<String, String> params, String tokenUrl) {
        String response = UnifiedHttpClient.getAdapter()
                .post(tokenUrl, OAuthJsonCodec.toJson(params),
                        new HttpHeader().add("Content-Type", MediaType.APPLICATION_JSON))
                .getBody();
        JsonNode accessTokenObject = toNode(response);
        checkResponse(accessTokenObject);
        return AuthToken.builder()
                .accessToken(getStringValue(accessTokenObject, Keys.OAUTH2.ACCESS_TOKEN))
                .expireIn(getIntValue(accessTokenObject, Keys.OAUTH2.EXPIRES_IN))
                .refreshToken(getStringValue(accessTokenObject, Keys.OAUTH2.REFRESH_TOKEN))
                .openId(getStringValue(accessTokenObject, Keys.OAUTH2.OPEN_ID))
                .tokenType(getStringValue(accessTokenObject, Keys.OAUTH2.TOKEN_TYPE))
                .build();
    }

    @Override
    public String authorize(String state) {
        return UrlBuilder.fromBaseUrl(source.authorize())
                .queryParam(Keys.OAUTH2.CLIENT_ID, config.getClientId())
                .queryParam(Keys.OAUTH2.REDIRECT_URI, GlobalAuthUtils.urlEncode(config.getRedirectUri()))
                .queryParam(Keys.OAUTH2.RESPONSE_TYPE, Keys.OAUTH2.CODE)
                .queryParam(Keys.OAUTH2.STATE, getRealState(state))
                .build();
    }

    private void checkResponse(JsonNode jsonNode) {
        if (getIntValue(jsonNode, Keys.OAUTH2.CODE) != 0) {
            throw new AuthException(getStringValue(jsonNode, Keys.USERINFO.MESSAGE));
        }
    }
}
