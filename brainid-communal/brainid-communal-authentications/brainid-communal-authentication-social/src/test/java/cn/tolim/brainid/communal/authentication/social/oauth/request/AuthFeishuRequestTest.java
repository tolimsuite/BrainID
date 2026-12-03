package cn.tolim.brainid.communal.authentication.social.oauth.request;

import cn.tolim.brainid.communal.authentication.social.oauth.MemoryAuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.http.RecordingHttpAdapter;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthFeishuRequestTest {

    private static AuthConfig config() {
        return AuthConfig.builder()
                .clientId("feishu-client")
                .clientSecret("feishu-secret")
                .redirectUri("https://example.com/callback")
                .build();
    }

    @Test
    void authorizeBuildsPassportUrlWithEncodedRedirectUri() {
        AuthFeishuRequest request = new AuthFeishuRequest(config(), new MemoryAuthStateCache());

        String url = request.authorize("feishu-state");

        assertThat(url)
                .startsWith("https://passport.feishu.cn/suite/passport/oauth/authorize?")
                .contains("client_id=feishu-client")
                .contains("redirect_uri=https%3A%2F%2Fexample.com%2Fcallback")
                .contains("response_type=code")
                .contains("state=feishu-state");
    }

    @Test
    void loginUsesAppAccessTokenAndMapsPassportUserInfo() {
        try (RecordingHttpAdapter adapter = new RecordingHttpAdapter()) {
            adapter.respond("{\"code\":0,\"app_access_token\":\"app-token\"}");
            adapter.respond("""
                    {"code":0,"access_token":"user-token","refresh_token":"refresh-1",
                     "expires_in":7200,"token_type":"Bearer","open_id":"open-1"}
                    """);
            adapter.respond("""
                    {"code":0,"union_id":"union-1","name":"Alice",
                     "avatar_url":"https://img/avatar","email":"alice@example.com"}
                    """);
            MemoryAuthStateCache stateCache = new MemoryAuthStateCache();
            AuthFeishuRequest request = new AuthFeishuRequest(config(), stateCache);
            request.authorize("feishu-state");

            AuthResponse<AuthUser> response = request.login(
                    AuthCallback.builder().code("code-1").state("feishu-state").build());

            assertThat(response.ok()).isTrue();
            AuthUser user = response.getData();
            assertThat(user.getUuid()).isEqualTo("union-1");
            assertThat(user.getUsername()).isEqualTo("Alice");
            assertThat(user.getNickname()).isEqualTo("Alice");
            assertThat(user.getAvatar()).isEqualTo("https://img/avatar");
            assertThat(user.getEmail()).isEqualTo("alice@example.com");
            assertThat(user.getSource()).isEqualTo("FEISHU");
            assertThat(user.getToken().getAccessToken()).isEqualTo("user-token");
            assertThat(user.getToken().getRefreshToken()).isEqualTo("refresh-1");
            assertThat(user.getToken().getExpireIn()).isEqualTo(7200);
            assertThat(user.getToken().getTokenType()).isEqualTo("Bearer");
            assertThat(user.getToken().getOpenId()).isEqualTo("open-1");
            assertThat(stateCache.get("FEISHU:app_access_token:feishu-client")).isEqualTo("app-token");

            assertThat(adapter.requests()).hasSize(3);
            RecordingHttpAdapter.Request appTokenRequest = adapter.requests().getFirst();
            assertThat(appTokenRequest.method()).isEqualTo("POST");
            assertThat(appTokenRequest.url())
                    .isEqualTo("https://open.feishu.cn/open-apis/auth/v3/app_access_token/internal/");
            assertThat(appTokenRequest.body()).contains("\"app_id\":\"feishu-client\"")
                    .contains("\"app_secret\":\"feishu-secret\"");
            assertThat(appTokenRequest.headers()).containsEntry("Content-Type", "application/json");

            RecordingHttpAdapter.Request tokenRequest = adapter.requests().get(1);
            assertThat(tokenRequest.method()).isEqualTo("POST");
            assertThat(tokenRequest.url())
                    .isEqualTo("https://passport.feishu.cn/suite/passport/oauth/token");
            assertThat(tokenRequest.body())
                    .contains("\"app_access_token\":\"app-token\"")
                    .contains("\"grant_type\":\"authorization_code\"")
                    .contains("\"client_id\":\"feishu-client\"")
                    .contains("\"client_secret\":\"feishu-secret\"")
                    .contains("\"redirect_uri\":\"https://example.com/callback\"")
                    .contains("\"code\":\"code-1\"");

            RecordingHttpAdapter.Request userInfoRequest = adapter.requests().get(2);
            assertThat(userInfoRequest.method()).isEqualTo("GET");
            assertThat(userInfoRequest.url())
                    .isEqualTo("https://passport.feishu.cn/suite/passport/oauth/userinfo");
            assertThat(userInfoRequest.headers())
                    .containsEntry("Authorization", "Bearer user-token");
        }
    }

    @Test
    void loginReturnsProviderErrorResponse() {
        try (RecordingHttpAdapter adapter = new RecordingHttpAdapter()) {
            adapter.respond("{\"code\":99991663,\"message\":\"invalid app token\"}");
            AuthFeishuRequest request = new AuthFeishuRequest(config(), new MemoryAuthStateCache());
            request.authorize("feishu-state");

            AuthResponse<AuthUser> response = request.login(
                    AuthCallback.builder().code("bad-code").state("feishu-state").build());

            assertThat(response.ok()).isFalse();
            assertThat(response.getMsg()).isEqualTo("invalid app token");
        }
    }
}
