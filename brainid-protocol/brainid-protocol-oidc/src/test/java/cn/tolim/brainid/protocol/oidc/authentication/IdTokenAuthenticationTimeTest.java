package cn.tolim.brainid.protocol.oidc.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderAuthentication;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.security.Principal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContext;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.token.DefaultOAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.JwtGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;

class IdTokenAuthenticationTimeTest {

  @Test
  void generatesIdTokenAuthTimeFromIdentityProviderFactorAuthority() {
    RegisteredClient registeredClient =
        RegisteredClient.withId("registered-client")
            .clientId("portal")
            .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri("https://portal.example.com/login/oauth2/code/portal")
            .scope(OidcScopes.OPENID)
            .build();
    OAuth2AuthorizationRequest authorizationRequest =
        OAuth2AuthorizationRequest.authorizationCode()
            .clientId("portal")
            .authorizationUri("https://sso.example.com/oauth2/authorize")
            .redirectUri("https://portal.example.com/login/oauth2/code/portal")
            .state("state")
            .build();
    UserDetails principal =
        new UserDetails("user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    IdentityProviderAuthentication authentication =
        new IdentityProviderAuthentication(
            principal, IdentityProviderType.FEISHU_OAUTH, "feishu", principal.getAuthorities());
    FactorGrantedAuthority factorAuthority =
        authentication.getAuthorities().stream()
            .filter(FactorGrantedAuthority.class::isInstance)
            .map(FactorGrantedAuthority.class::cast)
            .findFirst()
            .orElseThrow();
    OAuth2Authorization authorization =
        OAuth2Authorization.withRegisteredClient(registeredClient)
            .id("authorization-id")
            .principalName("alice")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .authorizedScopes(Set.of(OidcScopes.OPENID))
            .attribute(OAuth2AuthorizationRequest.class.getName(), authorizationRequest)
            .attribute(Principal.class.getName(), authentication)
            .build();
    AuthorizationServerSettings settings =
        AuthorizationServerSettings.builder().issuer("https://sso.example.com").build();
    AuthorizationServerContext authorizationServerContext =
        new AuthorizationServerContext() {
          @Override
          public String getIssuer() {
            return settings.getIssuer();
          }

          @Override
          public AuthorizationServerSettings getAuthorizationServerSettings() {
            return settings;
          }
        };
    OAuth2TokenContext tokenContext =
        DefaultOAuth2TokenContext.builder()
            .registeredClient(registeredClient)
            .principal(authentication)
            .authorizationServerContext(authorizationServerContext)
            .authorization(authorization)
            .authorizedScopes(Set.of(OidcScopes.OPENID))
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .tokenType(new OAuth2TokenType(OidcParameterNames.ID_TOKEN))
            .put(
                SessionInformation.class,
                new SessionInformation(principal, "hashed-session-id", new Date()))
            .build();
    JwtEncoder jwtEncoder = mock(JwtEncoder.class);
    when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
        .thenReturn(
            Jwt.withTokenValue("id-token").header("alg", "RS256").claim("sub", "alice").build());
    JwtGenerator jwtGenerator = new JwtGenerator(jwtEncoder);

    Jwt generated = jwtGenerator.generate(tokenContext);

    ArgumentCaptor<JwtEncoderParameters> parametersCaptor =
        ArgumentCaptor.forClass(JwtEncoderParameters.class);
    verify(jwtEncoder).encode(parametersCaptor.capture());
    assertThat(generated).isNotNull();
    Object authTime =
        parametersCaptor.getValue().getClaims().getClaim(IdTokenClaimNames.AUTH_TIME);
    assertThat(authTime).isNotNull();
    Instant authTimeInstant = authTime instanceof Date date ? date.toInstant() : (Instant) authTime;
    assertThat(authTimeInstant)
        .isEqualTo(factorAuthority.getIssuedAt().truncatedTo(ChronoUnit.MILLIS));
  }
}
