package cn.tolim.brainid.authentication.dingtalk.filter;

import static cn.tolim.brainid.authentication.core.IdentityProviderType.DINGTALK_OAUTH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClient;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.authentication.dingtalk.DingTalkIdentityProviderOAuth2Config;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.web.util.UriComponentsBuilder;

class DingtalkOAuth2AuthorizationRequestRedirectFilterTest {

  @Test
  void redirectsToDingTalkAuthorizationEndpoint() throws Exception {
    SupportProperties supportProperties = new SupportProperties();
    supportProperties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    supportProperties.getServer().setAuthPublicBaseUrl("https://sso.example.com");
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getBean(SupportProperties.class)).thenReturn(supportProperties);
    ApplicationContextHelp.setApplicationContext(applicationContext);

    DingTalkIdentityProviderOAuth2Config config = new DingTalkIdentityProviderOAuth2Config();
    config.setAppKey("app-key");
    config.setAppSecret("app-secret");
    config.setCorpId("corp-id");
    RegisteredIdentityProviderClient<DingTalkIdentityProviderOAuth2Config> client =
        RegisteredIdentityProviderClient.<DingTalkIdentityProviderOAuth2Config>builder()
            .id("provider-id")
            .code("dingtalk")
            .name("DingTalk")
            .config(config)
            .build();
    RegisteredIdentityProviderClientRepository repository =
        mock(RegisteredIdentityProviderClientRepository.class);
    when(repository.<DingTalkIdentityProviderOAuth2Config>findByCode("dingtalk"))
        .thenReturn(Optional.of(client));
    DingtalkOAuth2AuthorizationRequestRedirectFilter filter =
        new DingtalkOAuth2AuthorizationRequestRedirectFilter(repository);
    MockHttpServletRequest request =
        new MockHttpServletRequest(
            "GET", DINGTALK_OAUTH.getAuthorizationPathPrefix() + "/dingtalk");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getStatus()).isEqualTo(302);
    assertThat(response.getRedirectedUrl())
        .startsWith("https://login.dingtalk.com/oauth2/auth")
        .contains("client_id=app-key")
        .contains("corpid")
        .contains("corpId=corp-id")
        .contains("prompt=consent");
    String redirectUri =
        URLDecoder.decode(
            UriComponentsBuilder.fromUriString(response.getRedirectedUrl())
                .build()
                .getQueryParams()
                .getFirst("redirect_uri"),
            StandardCharsets.UTF_8);
    assertThat(redirectUri)
        .isEqualTo(
            "https://sso.example.com" + DINGTALK_OAUTH.getLoginPathPrefix() + "/dingtalk");
    String state =
        UriComponentsBuilder.fromUriString(response.getRedirectedUrl())
            .build()
            .getQueryParams()
            .getFirst("state");
    request.addParameter("state", URLDecoder.decode(state, StandardCharsets.UTF_8));
    OAuth2AuthorizationRequest authorizationRequest =
        new HttpSessionOAuth2AuthorizationRequestRepository()
            .removeAuthorizationRequest(request, response);
    assertThat(authorizationRequest).isNotNull();
    assertThat(authorizationRequest.getClientId()).isEqualTo("app-key");
    assertThat(authorizationRequest.getState()).isNotBlank();
  }
}
