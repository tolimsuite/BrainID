package cn.tolim.brainid.communal.authentication.social.oauth.request;

import cn.tolim.brainid.communal.authentication.social.oauth.MemoryAuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.http.RecordingHttpAdapter;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthWeComRequestTest {

    private static AuthConfig config() {
        return AuthConfig.builder()
                .clientId("corp-id")
                .clientSecret("corp-secret")
                .agentId("100001")
                .redirectUri("https://oauth.example.com/apis/brainid.tolim.cn/v1alpha1/sign/logon/oauth20/callback/wecom")
                .build();
    }

    @Test
    void authorizeBuildsInAppOauthUrl() {
        AuthWeComRequest request = new AuthWeComRequest(config(), new MemoryAuthStateCache());

        String url = request.authorize("wecom-state");

        assertThat(url)
                .startsWith("https://open.weixin.qq.com/connect/oauth2/authorize?")
                .contains("appid=corp-id")
                .contains("agentid=100001")
                .contains("scope=snsapi_base")
                .contains("response_type=code")
                .contains("state=wecom-state")
                .contains("redirect_uri=https%3A%2F%2Foauth.example.com")
                .endsWith("#wechat_redirect");
    }

    @Test
    void loginMapsEnterpriseUserDetails() {
        try (RecordingHttpAdapter adapter = new RecordingHttpAdapter()) {
            adapter.respond("{\"errcode\":0,\"access_token\":\"corp-token\",\"expires_in\":7200}");
            adapter.respond("{\"errcode\":0,\"userid\":\"user-1\",\"openid\":\"open-1\"}");
            adapter.respond("""
                    {"errcode":0,"userid":"user-1","name":"Alice",
                     "email":"alice@example.com","avatar":"https://img/avatar"}
                    """);
            AuthWeComRequest request = new AuthWeComRequest(config(), new MemoryAuthStateCache());
            request.authorize("wecom-state");

            AuthResponse<AuthUser> response = request.login(
                    AuthCallback.builder().code("code-1").state("wecom-state").build());

            assertThat(response.ok()).isTrue();
            AuthUser user = response.getData();
            assertThat(user.getUuid()).isEqualTo("user-1");
            assertThat(user.getUsername()).isEqualTo("Alice");
            assertThat(user.getAvatar()).isEqualTo("https://img/avatar");
            assertThat(user.getEmail()).isEqualTo("alice@example.com");
            assertThat(user.getSource()).isEqualTo("WECOM");
            assertThat(user.getToken().getAccessToken()).isEqualTo("corp-token");
            assertThat(adapter.requests()).hasSize(3);
        }
    }

    @Test
    void loginReturnsProviderErrorResponse() {
        try (RecordingHttpAdapter adapter = new RecordingHttpAdapter()) {
            adapter.respond("{\"errcode\":40013,\"errmsg\":\"invalid corpid\"}");
            AuthWeComRequest request = new AuthWeComRequest(config(), new MemoryAuthStateCache());
            request.authorize("wecom-state");

            AuthResponse<AuthUser> response = request.login(
                    AuthCallback.builder().code("bad-code").state("wecom-state").build());

            assertThat(response.ok()).isFalse();
            assertThat(response.getMsg()).isEqualTo("invalid corpid");
        }
    }
}
