package cn.tolim.brainid.protocol.oidc;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.protocol.oidc.jackson.OidcProtocolJacksonModule;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

class OAuth2AuthorizationDeserializerTest {

  private final JsonMapper mapper =
      JsonMapper.builder()
          .addModules(
              SecurityJacksonModules.getModules(
                  getClass().getClassLoader(),
                  BasicPolymorphicTypeValidator.builder()
                      .allowIfSubType(OAuth2Authorization.class)
                      .allowIfSubType(org.springframework.security.oauth2.core.OAuth2Token.class)
                      .allowIfSubType(
                          org.springframework.security.oauth2.core.AuthorizationGrantType.class)
                      .allowIfSubType(
                          org.springframework.security.oauth2.core.OAuth2AccessToken.TokenType
                              .class)))
          .addModules(OidcProtocolJacksonModule.getModules())
          .build();

  @Test
  void roundTripsAuthorization() {
    RegisteredClient registeredClient =
        RegisteredClient.withId("registered-client-id")
            .clientId("client-id")
            .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri("https://app.example.com/callback")
            .scope("openid")
            .build();
    Instant issuedAt = Instant.parse("2026-01-01T00:00:00Z");
    OAuth2AuthorizationCode code =
        new OAuth2AuthorizationCode("code-value", issuedAt, issuedAt.plusSeconds(300));
    OAuth2AccessToken accessToken =
        new OAuth2AccessToken(
            OAuth2AccessToken.TokenType.BEARER,
            "access-token",
            issuedAt,
            issuedAt.plusSeconds(300),
            Set.of("openid"));
    OAuth2Authorization authorization =
        OAuth2Authorization.withRegisteredClient(registeredClient)
            .id("authorization-id")
            .principalName("alice")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .authorizedScopes(Set.of("openid"))
            .token(code)
            .accessToken(accessToken)
            .attribute("state", "state-value")
            .build();

    String json = mapper.writeValueAsString(authorization);
    OAuth2Authorization restored = mapper.readValue(json, OAuth2Authorization.class);

    assertThat(restored.getId()).isEqualTo("authorization-id");
    assertThat(restored.getRegisteredClientId()).isEqualTo("registered-client-id");
    assertThat(restored.getPrincipalName()).isEqualTo("alice");
    assertThat(restored.getAuthorizedScopes()).containsExactly("openid");
    assertThat((Object) restored.getAttribute("state")).isEqualTo("state-value");
    assertThat(restored.getToken(OAuth2AuthorizationCode.class).getToken().getTokenValue())
        .isEqualTo("code-value");
    assertThat(restored.getAccessToken().getToken().getTokenValue()).isEqualTo("access-token");
  }
}
