package cn.tolim.brainid.protocol.oidc.authorization.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.oidc.model.OidcProtocolConfig;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

class OidcConfigRegisteredClientRepositoryWrapperTest {

  @AfterEach
  void clearContext() {
    ApplicationContextHolder.resetContext();
  }

  @Test
  void appliesTheConfiguredAuthorizationCodeAndDeviceCodeLifetimes() {
    OidcProtocolConfig config = config();
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getAppId()).thenReturn("app-id");
    when(applicationContext.getClientId()).thenReturn("client-id");
    when(applicationContext.getConfig())
        .thenReturn(Map.of(OidcProtocolConfig.class.getName(), config));
    ApplicationContextHolder.setContext(applicationContext);

    RegisteredClient client =
        new OidcConfigRegisteredClientRepositoryWrapper(mock(RegisteredClientRepository.class))
            .findByClientId("client-id");

    assertThat(client.getTokenSettings().getAuthorizationCodeTimeToLive())
        .isEqualTo(Duration.ofMinutes(3));
    assertThat(client.getTokenSettings().getDeviceCodeTimeToLive())
        .isEqualTo(Duration.ofMinutes(7));
  }

  private static OidcProtocolConfig config() {
    return OidcProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("oidc")
        .clientAuthMethods(Set.of(ClientAuthenticationMethod.CLIENT_SECRET_BASIC.getValue()))
        .authGrantTypes(Set.of(AuthorizationGrantType.AUTHORIZATION_CODE.getValue()))
        .redirectUris(Set.of("https://app.example.com/callback"))
        .postLogoutRedirectUris(Set.of())
        .grantScopes(Set.of("openid"))
        .requireAuthConsent(false)
        .requireProofKey(false)
        .tokenEndpointAuthSigningAlgorithm("RS256")
        .authorizationCodeTimeToLive(Duration.ofMinutes(3))
        .deviceCodeTimeToLive(Duration.ofMinutes(7))
        .refreshTokenTimeToLive(Duration.ofMinutes(30))
        .accessTokenTimeToLive(Duration.ofMinutes(20))
        .idTokenTimeToLive(Duration.ofMinutes(30))
        .idTokenSignatureAlgorithm("RS256")
        .accessTokenFormat("reference")
        .reuseRefreshToken(false)
        .build();
  }
}
