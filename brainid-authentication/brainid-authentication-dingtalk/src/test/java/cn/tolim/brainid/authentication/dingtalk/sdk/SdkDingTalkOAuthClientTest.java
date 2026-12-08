package cn.tolim.brainid.authentication.dingtalk.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import cn.tolim.brainid.authentication.core.error.AuthenticationProviderException;
import cn.tolim.brainid.authentication.dingtalk.config.DingTalkAuthenticationProperties;
import cn.tolim.brainid.authentication.dingtalk.error.DingTalkAuthenticationRejectedException;
import cn.tolim.brainid.authentication.dingtalk.error.DingTalkErrorCodes;
import cn.tolim.brainid.authentication.dingtalk.model.DingTalkUser;
import com.aliyun.dingtalkcontact_1_0.models.GetUserHeaders;
import com.aliyun.dingtalkcontact_1_0.models.GetUserResponse;
import com.aliyun.dingtalkcontact_1_0.models.GetUserResponseBody;
import com.aliyun.dingtalkoauth2_1_0.models.GetUserTokenRequest;
import com.aliyun.dingtalkoauth2_1_0.models.GetUserTokenResponse;
import com.aliyun.dingtalkoauth2_1_0.models.GetUserTokenResponseBody;
import com.aliyun.tea.TeaException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SdkDingTalkOAuthClientTest {

    private static final DingTalkAuthenticationProperties PROPERTIES = new DingTalkAuthenticationProperties(
            "test-client-id",
            "test-client-secret",
            "https://login.dingtalk.com/oauth2/auth",
            "openid",
            "",
            Duration.ofMinutes(10));
    private static final String AUTHORIZATION_CODE = "test-authorization-code";
    private static final String USER_ACCESS_TOKEN = "test-user-access-token";

    private final com.aliyun.dingtalkoauth2_1_0.Client oauth2Client =
            mock(com.aliyun.dingtalkoauth2_1_0.Client.class);
    private final com.aliyun.dingtalkcontact_1_0.Client contactClient =
            mock(com.aliyun.dingtalkcontact_1_0.Client.class);
    private final SdkDingTalkOAuthClient client =
            new SdkDingTalkOAuthClient(oauth2Client, contactClient, PROPERTIES);

    @Test
    void exchangesAuthorizationCodeForUserAccessToken() throws Exception {
        when(oauth2Client.getUserTokenWithOptions(any(), any(), any()))
                .thenReturn(tokenResponse(USER_ACCESS_TOKEN));

        String userAccessToken = client.userAccessToken(AUTHORIZATION_CODE);

        assertThat(userAccessToken).isEqualTo(USER_ACCESS_TOKEN);
        ArgumentCaptor<GetUserTokenRequest> request = ArgumentCaptor.forClass(GetUserTokenRequest.class);
        verify(oauth2Client).getUserTokenWithOptions(request.capture(), any(), any());
        assertThat(request.getValue().getClientId()).isEqualTo("test-client-id");
        assertThat(request.getValue().getClientSecret()).isEqualTo("test-client-secret");
        assertThat(request.getValue().getCode()).isEqualTo(AUTHORIZATION_CODE);
        assertThat(request.getValue().getGrantType()).isEqualTo("authorization_code");
    }

    @Test
    void requestsCurrentUserWithUserAccessToken() throws Exception {
        when(contactClient.getUserWithOptions(any(), any(), any()))
                .thenReturn(userResponse("open-1", "union-1", "Tester"));

        DingTalkUser user = client.user(USER_ACCESS_TOKEN);

        assertThat(user).isEqualTo(new DingTalkUser("open-1", "union-1", "Tester"));
        ArgumentCaptor<GetUserHeaders> headers = ArgumentCaptor.forClass(GetUserHeaders.class);
        verify(contactClient).getUserWithOptions(eq("me"), headers.capture(), any());
        assertThat(headers.getValue().getXAcsDingtalkAccessToken()).isEqualTo(USER_ACCESS_TOKEN);
    }

    @Test
    void mapsRejectedAuthorizationCodeToDomainRejection() throws Exception {
        when(oauth2Client.getUserTokenWithOptions(any(), any(), any()))
                .thenThrow(teaException(400, "invalidAuthCode"));

        assertThatExceptionOfType(DingTalkAuthenticationRejectedException.class)
                .isThrownBy(() -> client.userAccessToken("expired-code"))
                .withMessage("dingtalk rejected the authorization code or user access token")
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(DingTalkErrorCodes.DINGTALK_AUTHENTICATION_REJECTED));
    }

    @Test
    void wrapsUnexpectedTokenServiceFailure() throws Exception {
        TeaException failure = teaException(500, "InternalError");
        when(oauth2Client.getUserTokenWithOptions(any(), any(), any())).thenThrow(failure);

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> client.userAccessToken(AUTHORIZATION_CODE))
                .withMessage("authentication provider failed: dingtalk")
                .withCause(failure);
    }

    @Test
    void wrapsFailureWithoutStatusCodeInProviderException() throws Exception {
        TeaException failure = new TeaException();
        failure.setCode("UnknownError");
        when(oauth2Client.getUserTokenWithOptions(any(), any(), any())).thenThrow(failure);

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> client.userAccessToken(AUTHORIZATION_CODE))
                .withMessage("authentication provider failed: dingtalk")
                .withCause(failure);
    }

    @Test
    void failsWhenTokenResponseHasNoAccessToken() throws Exception {
        when(oauth2Client.getUserTokenWithOptions(any(), any(), any())).thenReturn(tokenResponse(" "));

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> client.userAccessToken(AUTHORIZATION_CODE))
                .withMessage("authentication provider dingtalk failed: "
                        + "user access token response is missing accessToken");
    }

    @Test
    void mapsRejectedUserAccessTokenToDomainRejection() throws Exception {
        when(contactClient.getUserWithOptions(any(), any(), any()))
                .thenThrow(teaException(401, "InvalidAuthentication"));

        assertThatExceptionOfType(DingTalkAuthenticationRejectedException.class)
                .isThrownBy(() -> client.user(USER_ACCESS_TOKEN));
    }

    @Test
    void mapsForbiddenUserLookupToDomainRejection() throws Exception {
        when(contactClient.getUserWithOptions(any(), any(), any()))
                .thenThrow(teaException(403, "Forbidden.AccessDenied"));

        assertThatExceptionOfType(DingTalkAuthenticationRejectedException.class)
                .isThrownBy(() -> client.user(USER_ACCESS_TOKEN));
    }

    private static GetUserTokenResponse tokenResponse(String accessToken) {
        GetUserTokenResponseBody body = new GetUserTokenResponseBody();
        body.setAccessToken(accessToken);
        GetUserTokenResponse response = new GetUserTokenResponse();
        response.setBody(body);
        return response;
    }

    private static GetUserResponse userResponse(String openId, String unionId, String nick) {
        GetUserResponseBody body = new GetUserResponseBody();
        body.setOpenId(openId);
        body.setUnionId(unionId);
        body.setNick(nick);
        GetUserResponse response = new GetUserResponse();
        response.setBody(body);
        return response;
    }

    private static TeaException teaException(int statusCode, String code) {
        TeaException failure = new TeaException();
        failure.setStatusCode(statusCode);
        failure.setCode(code);
        return failure;
    }
}