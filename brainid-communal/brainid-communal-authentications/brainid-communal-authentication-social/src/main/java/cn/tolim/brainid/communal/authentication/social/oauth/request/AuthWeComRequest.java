package cn.tolim.brainid.communal.authentication.social.oauth.request;

import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthDefaultSource;
import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthResponseStatus;
import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthUserGender;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.http.UnifiedHttpClient;
import cn.tolim.brainid.communal.authentication.social.oauth.http.UrlBuilder;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthToken;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import cn.tolim.brainid.communal.authentication.social.oauth.util.GlobalAuthUtils;
import org.apache.commons.lang3.StringUtils;
import tools.jackson.databind.JsonNode;

public class AuthWeComRequest extends AuthDefaultRequest {

    private static final String AUTHORIZE_URL = "https://open.weixin.qq.com/connect/oauth2/authorize";
    private static final String ACCESS_TOKEN_URL = "https://qyapi.weixin.qq.com/cgi-bin/gettoken";
    private static final String USER_IDENTITY_URL = "https://qyapi.weixin.qq.com/cgi-bin/auth/getuserinfo";
    private static final String USER_DETAIL_URL = "https://qyapi.weixin.qq.com/cgi-bin/user/get";

    public AuthWeComRequest(AuthConfig config) {
        super(config, AuthDefaultSource.WECOM);
    }

    public AuthWeComRequest(AuthConfig config, AuthStateCache authStateCache) {
        super(config, AuthDefaultSource.WECOM, authStateCache);
    }

    @Override
    public String authorize(String state) {
        if (StringUtils.isBlank(config.getAgentId())) {
            throw new AuthException(AuthResponseStatus.PARAMETER_INCOMPLETE, source);
        }
        String url = UrlBuilder.fromBaseUrl(AUTHORIZE_URL)
                .queryParam("appid", config.getClientId())
                .queryParam("redirect_uri", GlobalAuthUtils.urlEncode(config.getRedirectUri()))
                .queryParam("response_type", "code")
                .queryParam("scope", "snsapi_base")
                .queryParam("state", getRealState(state))
                .queryParam("agentid", config.getAgentId())
                .build();
        return url + "#wechat_redirect";
    }

    @Override
    public AuthToken getAccessToken(AuthCallback authCallback) {
        String url = UrlBuilder.fromBaseUrl(ACCESS_TOKEN_URL)
                .queryParam("corpid", config.getClientId())
                .queryParam("corpsecret", config.getClientSecret())
                .build();
        JsonNode tokenNode = toNode(UnifiedHttpClient.getAdapter().get(url).getBody());
        checkResponse(tokenNode);
        return AuthToken.builder()
                .accessToken(getStringValue(tokenNode, "access_token"))
                .expireIn(getIntValue(tokenNode, "expires_in"))
                .code(authCallback.getCode())
                .build();
    }

    @Override
    public AuthUser getUserInfo(AuthToken authToken) {
        String identityUrl = UrlBuilder.fromBaseUrl(USER_IDENTITY_URL)
                .queryParam("access_token", authToken.getAccessToken())
                .queryParam("code", authToken.getCode())
                .build();
        JsonNode identityNode = toNode(UnifiedHttpClient.getAdapter().get(identityUrl).getBody());
        checkResponse(identityNode);

        String userId = getStringValue(identityNode, "userid");
        String openId = getStringValue(identityNode, "openid");
        String uuid = StringUtils.isNotBlank(userId) ? userId : openId;
        if (StringUtils.isBlank(uuid)) {
            throw new AuthException("WeCom returned no user identity");
        }

        JsonNode userNode = identityNode;
        if (StringUtils.isNotBlank(userId)) {
            String detailUrl = UrlBuilder.fromBaseUrl(USER_DETAIL_URL)
                    .queryParam("access_token", authToken.getAccessToken())
                    .queryParam("userid", userId)
                    .build();
            JsonNode detailNode = toNode(UnifiedHttpClient.getAdapter().get(detailUrl).getBody());
            if (getIntValue(detailNode, "errcode") == 0) {
                userNode = detailNode;
            }
        }

        String name = getStringValue(userNode, "name");
        return AuthUser.builder()
                .rawUserInfo(userNode)
                .uuid(uuid)
                .username(StringUtils.isNotBlank(name) ? name : uuid)
                .nickname(StringUtils.isNotBlank(name) ? name : uuid)
                .avatar(getStringValue(userNode, "avatar"))
                .email(getStringValue(userNode, "email"))
                .gender(AuthUserGender.UNKNOWN)
                .token(authToken)
                .source(source.toString())
                .build();
    }

    @Override
    public AuthResponse<AuthToken> refresh(AuthToken authToken) {
        throw new AuthException(AuthResponseStatus.UNSUPPORTED);
    }

    private void checkResponse(JsonNode jsonNode) {
        int errcode = getIntValue(jsonNode, "errcode");
        if (errcode != 0) {
            throw new AuthException(errcode, getStringValue(jsonNode, "errmsg"));
        }
    }
}
