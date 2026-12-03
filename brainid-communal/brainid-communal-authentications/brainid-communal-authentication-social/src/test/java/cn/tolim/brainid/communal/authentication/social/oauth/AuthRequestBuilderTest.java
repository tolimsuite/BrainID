package cn.tolim.brainid.communal.authentication.social.oauth;

import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthDingTalkRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthFeishuRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeChatOpenRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthRequestBuilderTest {

    private static Object build(String source) {
        return AuthRequestBuilder.builder()
                .source(source)
                .authConfig(config())
                .build();
    }

    private static AuthConfig config() {
        return AuthConfig.builder()
                .clientId("client")
                .clientSecret("secret")
                .redirectUri("https://example.com/callback")
                .build();
    }

    @Test
    void buildsAllSupportedProvidersCaseInsensitively() {
        for (String source : new String[]{"WeChatOpen", "wechatopen", "WECHAT_OPEN", "wEchAt_oPen"}) {
            assertThat(build(source)).isInstanceOf(AuthWeChatOpenRequest.class);
        }
        for (String source : new String[]{"DingTalk", "dingtalk", "DING_TALK"}) {
            assertThat(build(source)).isInstanceOf(AuthDingTalkRequest.class);
        }
        for (String source : new String[]{"Feishu", "feishu", "FEISHU"}) {
            assertThat(build(source)).isInstanceOf(AuthFeishuRequest.class);
        }
    }

    @Test
    void rejectsUnsupportedProvidersWithExplicitMessage() {
        for (String source : new String[]{"github", "gitee", "wechat_mp", "twitter", "unknown"}) {
            assertThatThrownBy(() -> build(source))
                    .isInstanceOf(AuthException.class)
                    .hasMessage("Unsupported provider: " + source);
        }
        assertThatThrownBy(() -> AuthRequestBuilder.builder().source("github").build())
                .isInstanceOf(AuthException.class)
                .hasMessage("Unsupported provider: github");
    }

    @Test
    void requiresSourceAndConfiguration() {
        assertThatThrownBy(() -> AuthRequestBuilder.builder()
                .source(null)
                .authConfig(config())
                .build())
                .isInstanceOf(AuthException.class)
                .hasMessage("Missing source or authConfig");
        assertThatThrownBy(() -> AuthRequestBuilder.builder()
                .source("")
                .authConfig(config())
                .build())
                .isInstanceOf(AuthException.class)
                .hasMessage("Missing source or authConfig");
        assertThatThrownBy(() -> AuthRequestBuilder.builder()
                .source("   ")
                .authConfig(config())
                .build())
                .isInstanceOf(AuthException.class)
                .hasMessage("Missing source or authConfig");
        assertThatThrownBy(() -> AuthRequestBuilder.builder()
                .source("wechatopen")
                .build())
                .isInstanceOf(AuthException.class)
                .hasMessage("Missing source or authConfig");
    }

    @Test
    void buildsConfigurationFromSourceFunction() {
        String url = AuthRequestBuilder.builder()
                .source("WeChatOpen")
                .authConfig(source -> AuthConfig.builder()
                        .clientId(source)
                        .clientSecret("secret")
                        .redirectUri("https://example.com/callback")
                        .build())
                .build()
                .authorize("state-1");

        assertThat(url).contains("appid=WeChatOpen");
    }

    @Test
    void usesSuppliedStateCache() {
        MemoryAuthStateCache stateCache = new MemoryAuthStateCache();
        AuthRequestBuilder.builder()
                .source("feishu")
                .authConfig(config())
                .authStateCache(stateCache)
                .build()
                .authorize("builder-state");

        assertThat(stateCache.containsKey("builder-state")).isTrue();
    }
}
