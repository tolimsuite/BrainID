package cn.tolim.brainid.communal.authentication.social.oauth.request;

import cn.tolim.brainid.communal.authentication.social.oauth.MemoryAuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthUserGender;
import cn.tolim.brainid.communal.authentication.social.oauth.http.RecordingHttpAdapter;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthWeChatOpenRequestTest {

    private static AuthConfig config() {
        return AuthConfig.builder()
                .clientId("wx-client")
                .clientSecret("wx-secret")
                .redirectUri("https://example.com/callback")
                .build();
    }

    @Test
    void authorizeBuildsUrlWithRequiredParameters() {
        AuthWeChatOpenRequest request = new AuthWeChatOpenRequest(config(), new MemoryAuthStateCache());

        String url = request.authorize("wechat-state");

        assertThat(url)
                .startsWith("https://open.weixin.qq.com/connect/qrconnect?")
                .contains("response_type=code")
                .contains("appid=wx-client")
                .contains("redirect_uri=https://example.com/callback")
                .contains("scope=snsapi_login")
                .contains("state=wechat-state");
    }

    @Test
    void loginMapsAccessTokenAndUserInfoThroughAdapter() {
        try (RecordingHttpAdapter adapter = new RecordingHttpAdapter()) {
            adapter.respond("""
                    {"errcode":0,"access_token":"wx-token","expires_in":7200,"refresh_token":"wx-refresh",
                     "openid":"openid-1","scope":"snsapi_login"}
                    """);
            adapter.respond("""
                    {"openid":"openid-1","nickname":"Alice","sex":"1","headimgurl":"https://img/avatar",
                     "country":"CN","province":"Shanghai","city":"Shanghai","unionid":"union-1"}
                    """);
            AuthWeChatOpenRequest request = new AuthWeChatOpenRequest(config(), new MemoryAuthStateCache());
            request.authorize("wechat-state");

            AuthResponse<AuthUser> response = request.login(
                    AuthCallback.builder().code("code-1").state("wechat-state").build());

            assertThat(response.ok()).isTrue();
            AuthUser user = response.getData();
            assertThat(user.getUuid()).isEqualTo("openid-1");
            assertThat(user.getUsername()).isEqualTo("Alice");
            assertThat(user.getNickname()).isEqualTo("Alice");
            assertThat(user.getAvatar()).isEqualTo("https://img/avatar");
            assertThat(user.getLocation()).isEqualTo("CN-Shanghai-Shanghai");
            assertThat(user.getGender()).isEqualTo(AuthUserGender.MALE);
            assertThat(user.getSource()).isEqualTo("WECHAT_OPEN");
            assertThat(user.getToken().getAccessToken()).isEqualTo("wx-token");
            assertThat(user.getToken().getRefreshToken()).isEqualTo("wx-refresh");

            assertThat(adapter.requests()).hasSize(2);
            assertThat(adapter.requests().getFirst().method()).isEqualTo("GET");
            assertThat(adapter.requests().getFirst().url())
                    .startsWith("https://api.weixin.qq.com/sns/oauth2/access_token?")
                    .contains("code=code-1", "appid=wx-client", "secret=wx-secret",
                            "grant_type=authorization_code");
            assertThat(adapter.requests().get(1).url())
                    .startsWith("https://api.weixin.qq.com/sns/userinfo?")
                    .contains("access_token=wx-token", "openid=openid-1", "lang=zh_CN");
        }
    }

    @Test
    void loginRejectsMissingStateBeforeCallingProvider() {
        try (RecordingHttpAdapter adapter = new RecordingHttpAdapter()) {
            AuthWeChatOpenRequest request = new AuthWeChatOpenRequest(config(), new MemoryAuthStateCache());

            AuthResponse<AuthUser> response = request.login(
                    AuthCallback.builder().code("code-1").state("missing").build());

            assertThat(response.ok()).isFalse();
            assertThat(response.getCode()).isEqualTo(5009);
            assertThat(adapter.requests()).isEmpty();
        }
    }

    @Test
    void loginReturnsProviderErrorResponse() {
        try (RecordingHttpAdapter adapter = new RecordingHttpAdapter()) {
            adapter.respond("{\"errcode\":40029,\"errmsg\":\"invalid code\"}");
            AuthWeChatOpenRequest request = new AuthWeChatOpenRequest(config(), new MemoryAuthStateCache());
            request.authorize("wechat-state");

            AuthResponse<AuthUser> response = request.login(
                    AuthCallback.builder().code("bad-code").state("wechat-state").build());

            assertThat(response.ok()).isFalse();
            assertThat(response.getCode()).isEqualTo(40029);
            assertThat(response.getMsg()).isEqualTo("invalid code");
        }
    }
}
