package cn.tolim.brainid.protocol.oidc;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderAuthentication;
import cn.tolim.brainid.protocol.oidc.jackson.OidcProtocolJacksonModule;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.security.Principal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import tools.jackson.databind.json.JsonMapper;

class OAuth2AuthorizationDeserializerTest {

  private final JsonMapper mapper =
      OidcProtocolJacksonModule.authorizationMapper(getClass().getClassLoader());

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

  @Test
  void roundTripsAuthorizationWithPrincipalDetails() {
    RegisteredClient registeredClient =
        RegisteredClient.withId("registered-client-id")
            .clientId("client-id")
            .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri("https://app.example.com/callback")
            .scope("openid")
            .build();
    UserDetails principal =
        new UserDetails(
            "user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    WebAuthenticationDetails details =
        new WebAuthenticationDetails(
            "127.0.0.1",
            "session-id",
            null,
            null,
            new AuthenticationProvider("oidc", "OIDC"),
            LocalDateTime.parse("2026-01-01T00:00:00"));
    UsernamePasswordAuthenticationToken authentication =
        UsernamePasswordAuthenticationToken.authenticated(
            principal, null, principal.getAuthorities());
    authentication.setDetails(details);
    OAuth2Authorization authorization =
        OAuth2Authorization.withRegisteredClient(registeredClient)
            .id("authorization-id")
            .principalName("alice")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .authorizedScopes(Set.of("openid"))
            .attribute(Principal.class.getName(), authentication)
            .build();

    String json = mapper.writeValueAsString(authorization);
    OAuth2Authorization restored = mapper.readValue(json, OAuth2Authorization.class);

    Authentication restoredAuthentication =
        restored.getAttribute(Principal.class.getName());
    assertThat(restoredAuthentication.getPrincipal()).isInstanceOf(UserDetails.class);
    assertThat(((UserDetails) restoredAuthentication.getPrincipal()).getId())
        .isEqualTo("user-1");
    assertThat(restoredAuthentication.getDetails())
        .isInstanceOf(WebAuthenticationDetails.class);
    assertThat(((WebAuthenticationDetails) restoredAuthentication.getDetails()).getRemoteAddress())
        .isEqualTo("127.0.0.1");
  }

  @Test
  void roundTripsAuthorizationWithIdentityProviderAuthentication() {
    RegisteredClient registeredClient =
        RegisteredClient.withId("registered-client-id")
            .clientId("client-id")
            .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri("https://app.example.com/callback")
            .scope("openid")
            .build();
    UserDetails principal =
        new UserDetails(
            "user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    IdentityProviderAuthentication authentication =
        new IdentityProviderAuthentication(
            principal, IdentityProviderType.FEISHU_OAUTH, "feishu", principal.getAuthorities());
    OAuth2Authorization authorization =
        OAuth2Authorization.withRegisteredClient(registeredClient)
            .id("authorization-id")
            .principalName("alice")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .authorizedScopes(Set.of("openid"))
            .attribute(Principal.class.getName(), authentication)
            .build();

    String json = mapper.writeValueAsString(authorization);
    OAuth2Authorization restored = mapper.readValue(json, OAuth2Authorization.class);

    Authentication restoredAuthentication =
        restored.getAttribute(Principal.class.getName());
    assertThat(restoredAuthentication).isInstanceOf(IdentityProviderAuthentication.class);
    IdentityProviderAuthentication restoredIdentityProvider =
        (IdentityProviderAuthentication) restoredAuthentication;
    assertThat(restoredIdentityProvider.getProviderType())
        .isEqualTo(IdentityProviderType.FEISHU_OAUTH);
    assertThat(restoredIdentityProvider.getProviderId()).isEqualTo("feishu");
    assertThat(restoredIdentityProvider.getPrincipal()).isInstanceOf(UserDetails.class);
    assertThat(restoredAuthentication.getAuthorities())
        .filteredOn(FactorGrantedAuthority.class::isInstance)
        .singleElement()
        .satisfies(
            authority ->
                assertThat(authority.getAuthority()).isEqualTo("FACTOR_FEISHU_OAUTH"));
  }
}
