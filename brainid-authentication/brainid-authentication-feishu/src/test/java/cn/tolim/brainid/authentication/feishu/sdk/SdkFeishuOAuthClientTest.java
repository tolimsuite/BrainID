package cn.tolim.brainid.authentication.feishu.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.authentication.core.error.AuthenticationProviderException;
import cn.tolim.brainid.authentication.feishu.error.FeishuAuthenticationRejectedException;
import cn.tolim.brainid.authentication.feishu.error.FeishuErrorCodes;
import cn.tolim.brainid.authentication.feishu.model.FeishuUser;
import com.lark.oapi.Client;
import com.lark.oapi.core.request.RequestOptions;
import com.lark.oapi.service.authen.AuthenService;
import com.lark.oapi.service.authen.v1.V1;
import com.lark.oapi.service.authen.v1.model.CreateAccessTokenReq;
import com.lark.oapi.service.authen.v1.model.CreateAccessTokenResp;
import com.lark.oapi.service.authen.v1.model.CreateAccessTokenRespBody;
import com.lark.oapi.service.authen.v1.model.GetUserInfoResp;
import com.lark.oapi.service.authen.v1.model.GetUserInfoRespBody;
import com.lark.oapi.service.authen.v1.resource.AccessToken;
import com.lark.oapi.service.authen.v1.resource.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SdkFeishuOAuthClientTest {

    private static final String AUTHORIZATION_CODE = "test-authorization-code";
    private static final String USER_ACCESS_TOKEN = "test-user-access-token";

    private final Client client = mock(Client.class);
    private final AuthenService authenService = mock(AuthenService.class);
    private final V1 v1 = mock(V1.class);
    private final AccessToken accessToken = mock(AccessToken.class);
    private final UserInfo userInfo = mock(UserInfo.class);
    private final SdkFeishuOAuthClient oauthClient = new SdkFeishuOAuthClient(client);

    @BeforeEach
    void setUp() {
        when(client.authen()).thenReturn(authenService);
        when(authenService.v1()).thenReturn(v1);
        when(v1.accessToken()).thenReturn(accessToken);
        when(v1.userInfo()).thenReturn(userInfo);
    }

    @Test
    void exchangesTheAuthorizationCodeForTheUserProfile() throws Exception {
        when(accessToken.create(any())).thenReturn(tokenResponse(0, USER_ACCESS_TOKEN));
        when(userInfo.get(any())).thenReturn(userInfoResponse(0, "ou_open", "on_union", "Test User"));

        String userAccessToken = oauthClient.userAccessToken(AUTHORIZATION_CODE);
        FeishuUser user = oauthClient.user(userAccessToken);

        assertThat(userAccessToken).isEqualTo(USER_ACCESS_TOKEN);
        assertThat(user).isEqualTo(new FeishuUser("ou_open", "on_union", "Test User"));
        ArgumentCaptor<CreateAccessTokenReq> request = ArgumentCaptor.forClass(CreateAccessTokenReq.class);
        verify(accessToken).create(request.capture());
        assertThat(request.getValue().getCreateAccessTokenReqBody().getGrantType())
                .isEqualTo("authorization_code");
        assertThat(request.getValue().getCreateAccessTokenReqBody().getCode())
                .isEqualTo(AUTHORIZATION_CODE);
        ArgumentCaptor<RequestOptions> options = ArgumentCaptor.forClass(RequestOptions.class);
        verify(userInfo).get(options.capture());
        assertThat(options.getValue().getUserAccessToken()).isEqualTo(USER_ACCESS_TOKEN);
    }

    @Test
    void mapsRejectedAuthorizationCodeToDomainRejection() throws Exception {
        when(accessToken.create(any())).thenReturn(tokenResponse(20003, null));

        assertThatExceptionOfType(FeishuAuthenticationRejectedException.class)
                .isThrownBy(() -> oauthClient.userAccessToken("expired-code"))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(FeishuErrorCodes.FEISHU_AUTHENTICATION_REJECTED));
    }

    @Test
    void mapsRejectedUserAccessTokenToDomainRejection() throws Exception {
        when(userInfo.get(any())).thenReturn(userInfoResponse(20005, null, null, null));

        assertThatExceptionOfType(FeishuAuthenticationRejectedException.class)
                .isThrownBy(() -> oauthClient.user(USER_ACCESS_TOKEN));
    }

    @Test
    void wrapsTransientProviderErrorCodesAsProviderFailures() throws Exception {
        when(accessToken.create(any())).thenReturn(tokenResponse(20050, null));

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> oauthClient.userAccessToken(AUTHORIZATION_CODE))
                .withMessage("authentication provider feishu failed: access token request failed with code 20050");
    }

    @Test
    void failsWhenTheTokenResponseHasNoAccessToken() throws Exception {
        when(accessToken.create(any())).thenReturn(tokenResponse(0, " "));

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> oauthClient.userAccessToken(AUTHORIZATION_CODE))
                .withMessage("authentication provider feishu failed: "
                        + "access token response is missing accessToken");
    }

    @Test
    void failsWhenTheUserInfoResponseHasNoData() throws Exception {
        GetUserInfoResp response = new GetUserInfoResp();
        response.setCode(0);
        when(userInfo.get(any())).thenReturn(response);

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> oauthClient.user(USER_ACCESS_TOKEN))
                .withMessage("authentication provider feishu failed: user info response is missing data");
    }

    @Test
    void wrapsTokenServiceTransportFailures() throws Exception {
        RuntimeException failure = new RuntimeException("connection reset");
        when(accessToken.create(any())).thenThrow(failure);

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> oauthClient.userAccessToken(AUTHORIZATION_CODE))
                .withMessage("authentication provider failed: feishu")
                .withCause(failure);
    }

    @Test
    void wrapsUserInfoTransportFailures() throws Exception {
        RuntimeException failure = new RuntimeException("connection reset");
        when(userInfo.get(any())).thenThrow(failure);

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> oauthClient.user(USER_ACCESS_TOKEN))
                .withMessage("authentication provider failed: feishu")
                .withCause(failure);
    }

    private static CreateAccessTokenResp tokenResponse(int code, String accessToken) {
        CreateAccessTokenRespBody body = new CreateAccessTokenRespBody();
        body.setAccessToken(accessToken);
        CreateAccessTokenResp response = new CreateAccessTokenResp();
        response.setCode(code);
        response.setData(body);
        return response;
    }

    private static GetUserInfoResp userInfoResponse(int code, String openId, String unionId, String name) {
        GetUserInfoRespBody body = new GetUserInfoRespBody();
        body.setOpenId(openId);
        body.setUnionId(unionId);
        body.setName(name);
        GetUserInfoResp response = new GetUserInfoResp();
        response.setCode(code);
        response.setData(body);
        return response;
    }
}