package cn.tolim.brainid.authentication.feishu.sdk;

import java.util.Set;

import cn.tolim.brainid.authentication.core.error.AuthenticationProviderException;
import cn.tolim.brainid.authentication.feishu.error.FeishuAuthenticationRejectedException;
import cn.tolim.brainid.authentication.feishu.model.FeishuUser;
import cn.tolim.brainid.authentication.feishu.provider.FeishuOAuthClient;
import com.lark.oapi.Client;
import com.lark.oapi.core.request.RequestOptions;
import com.lark.oapi.service.authen.v1.model.CreateAccessTokenReq;
import com.lark.oapi.service.authen.v1.model.CreateAccessTokenReqBody;
import com.lark.oapi.service.authen.v1.model.CreateAccessTokenResp;
import com.lark.oapi.service.authen.v1.model.CreateAccessTokenRespBody;
import com.lark.oapi.service.authen.v1.model.GetUserInfoResp;
import com.lark.oapi.service.authen.v1.model.GetUserInfoRespBody;

public final class SdkFeishuOAuthClient implements FeishuOAuthClient {

    private static final String PROVIDER = "feishu";
    private static final String GRANT_TYPE_AUTHORIZATION_CODE = "authorization_code";
    // codes that mean the user's authorization can no longer be used, as opposed to a provider outage
    private static final Set<Integer> REJECTION_CODES = Set.of(
            20003, 20004, 20005, 20008, 20009, 20010, 20021, 20022, 20023, 20024, 20065, 20066);

    private final Client client;

    public SdkFeishuOAuthClient(Client client) {
        this.client = client;
    }

    @Override
    public String userAccessToken(String code) {
        CreateAccessTokenResp response = createAccessToken(code);
        if (!response.success()) {
            throw responseFailure("access token request", response.getCode());
        }
        CreateAccessTokenRespBody body = response.getData();
        String accessToken = body == null ? null : body.getAccessToken();
        if (accessToken == null || accessToken.isBlank()) {
            throw new AuthenticationProviderException(PROVIDER, "access token response is missing accessToken", null);
        }
        return accessToken;
    }

    @Override
    public FeishuUser user(String userAccessToken) {
        GetUserInfoResp response = getUserInfo(userAccessToken);
        if (!response.success()) {
            throw responseFailure("user info request", response.getCode());
        }
        GetUserInfoRespBody body = response.getData();
        if (body == null) {
            throw new AuthenticationProviderException(PROVIDER, "user info response is missing data", null);
        }
        return new FeishuUser(body.getOpenId(), body.getUnionId(), body.getName());
    }

    private CreateAccessTokenResp createAccessToken(String code) {
        try {
            return client.authen().v1().accessToken().create(CreateAccessTokenReq.newBuilder()
                    .createAccessTokenReqBody(CreateAccessTokenReqBody.newBuilder()
                            .grantType(GRANT_TYPE_AUTHORIZATION_CODE)
                            .code(code)
                            .build())
                    .build());
        } catch (Exception e) {
            throw new AuthenticationProviderException(PROVIDER, e);
        }
    }

    private GetUserInfoResp getUserInfo(String userAccessToken) {
        try {
            return client.authen().v1().userInfo().get(
                    RequestOptions.newBuilder().userAccessToken(userAccessToken).build());
        } catch (Exception e) {
            throw new AuthenticationProviderException(PROVIDER, e);
        }
    }

    private static RuntimeException responseFailure(String operation, int code) {
        if (REJECTION_CODES.contains(code)) {
            return new FeishuAuthenticationRejectedException();
        }
        return new AuthenticationProviderException(PROVIDER, operation + " failed with code " + code, null);
    }
}