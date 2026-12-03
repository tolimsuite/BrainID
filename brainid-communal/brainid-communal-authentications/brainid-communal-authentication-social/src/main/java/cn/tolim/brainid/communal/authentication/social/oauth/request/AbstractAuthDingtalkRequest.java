package cn.tolim.brainid.communal.authentication.social.oauth.request;

import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthSource;
import cn.tolim.brainid.communal.authentication.social.oauth.constant.Keys;
import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthUserGender;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.http.UnifiedHttpClient;
import cn.tolim.brainid.communal.authentication.social.oauth.http.UrlBuilder;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthToken;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import cn.tolim.brainid.communal.authentication.social.oauth.util.GlobalAuthUtils;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.Map;

public abstract class AbstractAuthDingtalkRequest extends AuthDefaultRequest {

    protected AbstractAuthDingtalkRequest(AuthConfig config, AuthSource source) {
        super(config, source);
    }

    protected AbstractAuthDingtalkRequest(AuthConfig config, AuthSource source,
                                          AuthStateCache authStateCache) {
        super(config, source, authStateCache);
    }

    @Override
    public AuthToken getAccessToken(AuthCallback authCallback) {
        return AuthToken.builder().accessCode(authCallback.getCode()).build();
    }

    @Override
    public AuthUser getUserInfo(AuthToken authToken) {
        String code = authToken.getAccessCode();
        Map<String, String> params = new HashMap<>();
        params.put("tmp_auth_code", code);

        String response = UnifiedHttpClient.getAdapter().post(userInfoUrl(authToken), params, false).getBody();
        JsonNode responseObject = toNode(response);
        if (getIntValue(responseObject, Keys.RESPONSE_FIELDS.ERRCODE) != 0) {
            throw new AuthException(getStringValue(responseObject, Keys.RESPONSE_FIELDS.ERRMSG));
        }

        JsonNode userInfoObject = getObjectNode(responseObject, "user_info");
        AuthToken token = AuthToken.builder()
                .openId(getStringValue(userInfoObject, Keys.OAUTH2.SCOPES.OPENID))
                .unionId(getStringValue(userInfoObject, Keys.USERINFO.UNIONID))
                .build();
        return AuthUser.builder()
                .rawUserInfo(userInfoObject)
                .uuid(getStringValue(userInfoObject, Keys.USERINFO.UNIONID))
                .nickname(getStringValue(userInfoObject, "nick"))
                .username(getStringValue(userInfoObject, "nick"))
                .gender(AuthUserGender.UNKNOWN)
                .source(source.toString())
                .token(token)
                .build();
    }

    @Override
    public String authorize(String state) {
        return UrlBuilder.fromBaseUrl(source.authorize())
                .queryParam(Keys.OAUTH2.RESPONSE_TYPE, Keys.OAUTH2.CODE)
                .queryParam(Keys.OAUTH2.APPID, config.getClientId())
                .queryParam(Keys.OAUTH2.SCOPE, "snsapi_login")
                .queryParam(Keys.OAUTH2.REDIRECT_URI, config.getRedirectUri())
                .queryParam(Keys.OAUTH2.STATE, getRealState(state))
                .build();
    }

    @Override
    protected String userInfoUrl(AuthToken authToken) {
        String timestamp = Long.toString(System.currentTimeMillis());
        String signature = GlobalAuthUtils.generateDingTalkSignature(config.getClientSecret(), timestamp);
        return UrlBuilder.fromBaseUrl(source.userInfo())
                .queryParam("signature", signature)
                .queryParam("timestamp", timestamp)
                .queryParam("accessKey", config.getClientId())
                .build();
    }
}
