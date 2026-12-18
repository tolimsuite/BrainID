package cn.tolim.brainid.authentication.feishu.filter;

import static cn.tolim.brainid.authentication.core.IdentityProviderType.FEISHU_OAUTH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClient;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.authentication.feishu.FeiShuIdentityProviderOAuth2Config;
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

class FeiShuAuthorizationRequestRedirectFilterTest {

  @Test
  void redirectsToFeishuAuthorizationEndpoint() throws Exception {
    SupportProperties supportProperties = new SupportProperties();
    supportProperties.getServer().setPortalPublicBaseUrl("https://portal.example.com");
    supportProperties.getServer().setAuthPublicBaseUrl("https://sso.example.com");
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getBean(SupportProperties.class)).thenReturn(supportProperties);
    ApplicationContextHelp.setApplicationContext(applicationContext);

    FeiShuIdentityProviderOAuth2Config config = new FeiShuIdentityProviderOAuth2Config();
    config.setAppId("app-id");
    config.setAppSecret("app-secret");
    RegisteredIdentityProviderClient<FeiShuIdentityProviderOAuth2Config> client =
        RegisteredIdentityProviderClient.<FeiShuIdentityProviderOAuth2Config>builder()
            .id("provider-id")
            .code("feishu")
            .name("Feishu")
            .config(config)
            .build();
    RegisteredIdentityProviderClientRepository repository =
        mock(RegisteredIdentityProviderClientRepository.class);
    when(repository.<FeiShuIdentityProviderOAuth2Config>findByCode("feishu"))
        .thenReturn(Optional.of(client));
    FeiShuAuthorizationRequestRedirectFilter filter =
        new FeiShuAuthorizationRequestRedirectFilter(repository);
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", FEISHU_OAUTH.getAuthorizationPathPrefix() + "/feishu");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getStatus()).isEqualTo(302);
    assertThat(response.getRedirectedUrl())
        .startsWith("https://passport.feishu.cn/suite/passport/oauth/authorize")
        .contains("client_id=app-id")
        .contains("response_type=code");
    String redirectUri =
        URLDecoder.decode(
            UriComponentsBuilder.fromUriString(response.getRedirectedUrl())
                .build()
                .getQueryParams()
                .getFirst("redirect_uri"),
            StandardCharsets.UTF_8);
    assertThat(redirectUri)
        .isEqualTo("https://sso.example.com" + FEISHU_OAUTH.getLoginPathPrefix() + "/feishu");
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
    assertThat(authorizationRequest.getClientId()).isEqualTo("app-id");
    assertThat(authorizationRequest.getState()).isNotBlank();
  }
}
