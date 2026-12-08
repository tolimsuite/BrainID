package cn.tolim.brainid.authentication.dingtalk.sdk;

import java.util.HashMap;
import java.util.Set;

import cn.tolim.brainid.authentication.core.error.AuthenticationProviderException;
import cn.tolim.brainid.authentication.dingtalk.config.DingTalkAuthenticationProperties;
import cn.tolim.brainid.authentication.dingtalk.error.DingTalkAuthenticationRejectedException;
import cn.tolim.brainid.authentication.dingtalk.model.DingTalkUser;
import cn.tolim.brainid.authentication.dingtalk.provider.DingTalkOAuthClient;
import com.aliyun.dingtalkcontact_1_0.models.GetUserHeaders;
import com.aliyun.dingtalkcontact_1_0.models.GetUserResponse;
import com.aliyun.dingtalkcontact_1_0.models.GetUserResponseBody;
import com.aliyun.dingtalkoauth2_1_0.models.GetUserTokenRequest;
import com.aliyun.dingtalkoauth2_1_0.models.GetUserTokenResponse;
import com.aliyun.tea.TeaException;
import com.aliyun.teautil.models.RuntimeOptions;

public final class SdkDingTalkOAuthClient implements DingTalkOAuthClient {

    private static final String PROVIDER = "dingtalk";
    private static final String AUTHORIZATION_CODE_GRANT = "authorization_code";
    private static final String CURRENT_USER = "me";
    private static final Set<Integer> REJECTED_STATUS_CODES = Set.of(400, 401, 403);

    private final com.aliyun.dingtalkoauth2_1_0.Client oauthClient;
    private final com.aliyun.dingtalkcontact_1_0.Client contactClient;
    private final DingTalkAuthenticationProperties properties;

    public SdkDingTalkOAuthClient(
            com.aliyun.dingtalkoauth2_1_0.Client oauthClient,
            com.aliyun.dingtalkcontact_1_0.Client contactClient,
            DingTalkAuthenticationProperties properties) {
        this.oauthClient = oauthClient;
        this.contactClient = contactClient;
        this.properties = properties;
    }

    @Override
    public String userAccessToken(String code) {
        GetUserTokenRequest request = new GetUserTokenRequest()
                .setClientId(properties.clientId())
                .setClientSecret(properties.clientSecret())
                .setCode(code)
                .setGrantType(AUTHORIZATION_CODE_GRANT);
        GetUserTokenResponse response = requestUserToken(request);
        String accessToken = response.getBody() == null ? null : response.getBody().getAccessToken();
        if (accessToken == null || accessToken.isBlank()) {
            throw new AuthenticationProviderException(
                    PROVIDER, "user access token response is missing accessToken", null);
        }
        return accessToken;
    }

    @Override
    public DingTalkUser user(String userAccessToken) {
        GetUserHeaders headers = new GetUserHeaders().setXAcsDingtalkAccessToken(userAccessToken);
        GetUserResponse response = requestCurrentUser(headers);
        GetUserResponseBody body = response.getBody();
        if (body == null) {
            throw new AuthenticationProviderException(PROVIDER, "user response is missing body", null);
        }
        return new DingTalkUser(body.getOpenId(), body.getUnionId(), body.getNick());
    }

    private GetUserTokenResponse requestUserToken(GetUserTokenRequest request) {
        try {
            return oauthClient.getUserTokenWithOptions(request, new HashMap<>(), new RuntimeOptions());
        } catch (TeaException e) {
            throw translate(e);
        } catch (Exception e) {
            throw new AuthenticationProviderException(PROVIDER, e);
        }
    }

    private GetUserResponse requestCurrentUser(GetUserHeaders headers) {
        try {
            return contactClient.getUserWithOptions(CURRENT_USER, headers, new RuntimeOptions());
        } catch (TeaException e) {
            throw translate(e);
        } catch (Exception e) {
            throw new AuthenticationProviderException(PROVIDER, e);
        }
    }

    private static RuntimeException translate(TeaException failure) {
        Integer statusCode = failure.getStatusCode();
        if (statusCode != null && REJECTED_STATUS_CODES.contains(statusCode)) {
            return new DingTalkAuthenticationRejectedException();
        }
        return new AuthenticationProviderException(PROVIDER, failure);
    }
}