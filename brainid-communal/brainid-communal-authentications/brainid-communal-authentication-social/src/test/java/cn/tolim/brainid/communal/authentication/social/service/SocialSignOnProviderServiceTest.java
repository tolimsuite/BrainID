package cn.tolim.brainid.communal.authentication.social.service;

import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthDefaultSource;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthDingTalkRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthFeishuRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeChatOpenRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeComRequest;
import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import cn.tolim.brainid.communal.data.social.entity.SocialsProviderLogin;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SocialSignOnProviderServiceTest {

    private static SocialSignOnProviderService serviceWithProviders(String instId) {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        List<SocialsProvider> providers = List.of(
                provider("WeChatOpen", "wx-client"),
                provider("DingTalk", "ding-client"),
                provider("Feishu", "feishu-client"),
                provider("WeCom", "wecom-client"),
                provider("Github", "legacy-client"));
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(instId)))
                .thenReturn(providers);
        return new SocialSignOnProviderService(jdbcTemplate);
    }

    private static SocialsProvider provider(String name, String clientId) {
        SocialsProvider provider = new SocialsProvider();
        provider.setProvider(name);
        provider.setProviderName(name);
        provider.setClientId(clientId);
        provider.setClientSecret("secret");
        provider.setDisplay("true");
        provider.setStatus(1);
        provider.setInstId("1");
        return provider;
    }

    @Test
    void exposesOnlySupportedProviderKeys() {
        assertThat(AuthDefaultSource.values())
                .extracting(Enum::name)
                .containsExactlyInAnyOrder("WECHAT_OPEN", "DINGTALK", "FEISHU", "WECOM");
    }

    @Test
    void buildsOnlySupportedRequestsCaseInsensitively() {
        String instId = "inst-request";
        SocialSignOnProviderService service = serviceWithProviders(instId);
        service.loadSocials(instId);

        assertThat(service.getAuthRequest(instId, "wechatopen", "https://example.com"))
                .isInstanceOf(AuthWeChatOpenRequest.class);
        assertThat(service.getAuthRequest(instId, "DINGTALK", "https://example.com"))
                .isInstanceOf(AuthDingTalkRequest.class);
        assertThat(service.getAuthRequest(instId, "Feishu", "https://example.com"))
                .isInstanceOf(AuthFeishuRequest.class);
        assertThat(service.getAuthRequest(instId, "WeCom", "https://example.com"))
                .isInstanceOf(AuthWeComRequest.class);
        assertThatThrownBy(() -> service.getAuthRequest(instId, "github", "https://example.com"))
                .isInstanceOf(AuthException.class)
                .hasMessageContaining("Unsupported provider");
    }

    @Test
    void loadsOnlySupportedProvidersAndSkipsLegacyRecords() {
        String instId = "inst-load";
        SocialSignOnProviderService service = serviceWithProviders(instId);

        SocialsProviderLogin login = service.loadSocials(instId);

        assertThat(login.getProviders())
                .extracting(SocialsProvider::getProvider)
                .containsExactly("WeChatOpen", "DingTalk", "Feishu", "WeCom");
        assertThat(service.get(instId, "github")).isNull();
    }

    @Test
    void returnsUuidAsTheAccountIdForAllSupportedProviders() {
        SocialSignOnProviderService service = serviceWithProviders("inst-account");
        AuthUser user = AuthUser.builder().uuid("union-1").username("alice").build();
        AuthResponse<AuthUser> response = AuthResponse.<AuthUser>builder()
                .code(2000)
                .data(user)
                .build();

        assertThat(service.getAccountId("WeChatOpen", response)).isEqualTo("union-1");
        assertThat(service.getAccountId("DingTalk", response)).isEqualTo("union-1");
        assertThat(service.getAccountId("Feishu", response)).isEqualTo("union-1");
        assertThat(service.getAccountId("WeCom", response)).isEqualTo("union-1");
    }
}
