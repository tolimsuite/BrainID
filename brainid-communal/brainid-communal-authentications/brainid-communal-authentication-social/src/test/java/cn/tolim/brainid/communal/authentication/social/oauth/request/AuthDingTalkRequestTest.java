package cn.tolim.brainid.communal.authentication.social.oauth.request;

import cn.tolim.brainid.communal.authentication.social.oauth.MemoryAuthStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.http.RecordingHttpAdapter;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AuthDingTalkRequestTest {

    private static AuthConfig config() {
        return AuthConfig.builder()
                .clientId("ding-client")
                .clientSecret("ding-secret")
                .redirectUri("https://example.com/callback")
                .build();
    }

    @Test
    void authorizeBuildsUrlWithRequiredParameters() {
        AuthDingTalkRequest request = new AuthDingTalkRequest(config(), new MemoryAuthStateCache());

        String url = request.authorize("ding-state");

        assertThat(url)
                .startsWith("https://oapi.dingtalk.com/connect/qrconnect?")
                .contains("response_type=code")
                .contains("appid=ding-client")
                .contains("scope=snsapi_login")
                .contains("redirect_uri=https://example.com/callback")
                .contains("state=ding-state");
    }

    @Test
    void loginMapsUserInfoAndSignsUserInfoRequest() {
        try (RecordingHttpAdapter adapter = new RecordingHttpAdapter()) {
            adapter.respond("""
                    {"errcode":0,"errmsg":"ok","user_info":{"nick":"Ding",
                     "unionid":"union-1","openid":"open-1"}}
                    """);
            AuthDingTalkRequest request = new AuthDingTalkRequest(config(), new MemoryAuthStateCache());
            request.authorize("ding-state");

            AuthResponse<AuthUser> response = request.login(
                    AuthCallback.builder().code("code-1").state("ding-state").build());

            assertThat(response.ok()).isTrue();
            AuthUser user = response.getData();
            assertThat(user.getUuid()).isEqualTo("union-1");
            assertThat(user.getUsername()).isEqualTo("Ding");
            assertThat(user.getNickname()).isEqualTo("Ding");
            assertThat(user.getSource()).isEqualTo("DINGTALK");
            assertThat(user.getToken().getOpenId()).isEqualTo("open-1");
            assertThat(user.getToken().getUnionId()).isEqualTo("union-1");

            assertThat(adapter.requests()).hasSize(1);
            RecordingHttpAdapter.Request recorded = adapter.requests().getFirst();
            assertThat(recorded.method()).isEqualTo("POST");
            assertThat(recorded.url())
                    .startsWith("https://oapi.dingtalk.com/sns/getuserinfo_bycode?")
                    .contains("signature=", "timestamp=", "accessKey=ding-client");
            assertThat(recorded.params()).isEqualTo(Map.of("tmp_auth_code", "code-1"));
            assertThat(recorded.encode()).isFalse();
        }
    }

    @Test
    void loginReturnsProviderErrorResponse() {
        try (RecordingHttpAdapter adapter = new RecordingHttpAdapter()) {
            adapter.respond("{\"errcode\":40078,\"errmsg\":\"invalid code\"}");
            AuthDingTalkRequest request = new AuthDingTalkRequest(config(), new MemoryAuthStateCache());
            request.authorize("ding-state");

            AuthResponse<AuthUser> response = request.login(
                    AuthCallback.builder().code("bad-code").state("ding-state").build());

            assertThat(response.ok()).isFalse();
            assertThat(response.getMsg()).isEqualTo("invalid code");
        }
    }
}
