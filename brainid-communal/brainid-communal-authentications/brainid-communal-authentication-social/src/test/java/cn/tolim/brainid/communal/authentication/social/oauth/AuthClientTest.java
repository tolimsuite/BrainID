package cn.tolim.brainid.communal.authentication.social.oauth;

import cn.tolim.brainid.communal.authentication.social.oauth.cache.AuthDefaultStateCache;
import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.http.RecordingHttpAdapter;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthDingTalkRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthFeishuRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeChatOpenRequest;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthClientTest {

    private static AuthConfig config(String clientId) {
        return AuthConfig.builder()
                .clientId(clientId)
                .clientSecret("secret")
                .redirectUri("https://example.com/callback")
                .build();
    }

    @Test
    void buildsAllSupportedSourcesCaseInsensitivelyAndCreatesFreshRequests() {
        AuthClient client = new AuthClient(Map.of(
                "WeChatOpen", config("wx-client"),
                "DingTalk", config("ding-client"),
                "Feishu", config("feishu-client")), new MemoryAuthStateCache());

        assertThat(client.getAuthRequest("WECHATOPEN")).isInstanceOf(AuthWeChatOpenRequest.class);
        assertThat(client.getAuthRequest("dingtalk")).isInstanceOf(AuthDingTalkRequest.class);
        assertThat(client.getAuthRequest("Feishu")).isInstanceOf(AuthFeishuRequest.class);
        assertThat(client.getAuthRequest("wechatopen"))
                .isNotSameAs(client.getAuthRequest("wechatopen"));
        assertThat(client.authorize("WECHAT_OPEN", "client-state")).contains("state=client-state");
    }

    @Test
    void normalizationDoesNotDependOnDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            AuthClient client = new AuthClient(Map.of("WECHAT_OPEN", config("wx-client")),
                    new MemoryAuthStateCache());
            assertThat(client.getAuthRequest("WeChatOpen")).isInstanceOf(AuthWeChatOpenRequest.class);
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void rejectsInvalidConfigurationMaps() {
        assertThatThrownBy(() -> new AuthClient(null)).isInstanceOf(AuthException.class);
        assertThatThrownBy(() -> new AuthClient(Map.of())).isInstanceOf(AuthException.class);

        for (String key : new String[]{null, "", " \t"}) {
            Map<String, AuthConfig> configs = new HashMap<>();
            configs.put(key, config("client"));
            assertThatThrownBy(() -> new AuthClient(configs)).isInstanceOf(AuthException.class);
        }

        Map<String, AuthConfig> nullConfig = new HashMap<>();
        nullConfig.put("wechatopen", null);
        assertThatThrownBy(() -> new AuthClient(nullConfig)).isInstanceOf(AuthException.class);
        assertThatThrownBy(() -> new AuthClient(Map.of(
                "WeChatOpen", config("one"), "wechatopen", config("two"))))
                .isInstanceOf(AuthException.class)
                .hasMessageContaining("Duplicate platform configuration");
    }

    @Test
    void rejectsMissingSourcesAndNullCallback() {
        AuthClient client = new AuthClient(Map.of("wechatopen", config("wx-client")));

        for (String source : new String[]{null, "", " ", "github"}) {
            assertThatThrownBy(() -> client.getAuthRequest(source)).isInstanceOf(AuthException.class);
        }
        assertThatThrownBy(() -> client.getAuthRequest("github"))
                .isInstanceOf(AuthException.class)
                .hasMessageContaining("No configuration for platform");
        assertThatThrownBy(() -> client.login("wechatopen", null))
                .isInstanceOf(AuthException.class)
                .hasMessage("Authorization callback must not be null");
    }

    @Test
    void snapshotsConfigurationMapAtConstruction() {
        Map<String, AuthConfig> configs = new HashMap<>();
        configs.put("WeChatOpen", config("wx-client"));
        AuthClient client = new AuthClient(configs, new MemoryAuthStateCache());

        configs.clear();
        configs.put("Feishu", config("feishu-client"));

        assertThat(client.getAuthRequest("wechatopen")).isInstanceOf(AuthWeChatOpenRequest.class);
    }

    @Test
    void nullCacheUsesDefaultStateCache() {
        AuthClient client = new AuthClient(Map.of("WeChatOpen", config("wx-client")), null);
        String state = "default-cache-state";
        try {
            client.authorize("wechatopen", state);
            assertThat(AuthDefaultStateCache.INSTANCE.containsKey(state)).isTrue();
        } finally {
            AuthDefaultStateCache.INSTANCE.expire(state);
        }
    }

    @Test
    void customCacheIsSharedAcrossRequestsForLogin() {
        try (RecordingHttpAdapter adapter = new RecordingHttpAdapter()) {
            adapter.respond("""
                    {"access_token":"wx-token","expires_in":7200,"refresh_token":"wx-refresh",
                     "openid":"openid-1"}
                    """);
            adapter.respond("""
                    {"openid":"openid-1","nickname":"Alice","sex":"1","headimgurl":"https://img/a",
                     "country":"CN","province":"Shanghai","city":"Shanghai"}
                    """);
            MemoryAuthStateCache stateCache = new MemoryAuthStateCache();
            AuthClient client = new AuthClient(Map.of("WeChatOpen", config("wx-client")), stateCache);
            client.authorize("wechatopen", "client-state");

            assertThat(stateCache.containsKey("client-state")).isTrue();
            assertThat(client.login("wechatopen", "code-1", "missing").ok()).isFalse();
            assertThat(adapter.requests()).isEmpty();

            AuthResponse<AuthUser> response = client.login("wechatopen", "code-1", "client-state");
            assertThat(response.ok()).isTrue();
            assertThat(response.getData().getUsername()).isEqualTo("Alice");
            assertThat(adapter.requests()).hasSize(2);
        }
    }
}
