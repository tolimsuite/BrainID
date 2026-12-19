package cn.tolim.brainid.protocol.oidc.authorization.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.oidc.model.OidcProtocolConfig;
import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationImplicitRequestAuthenticationProvider;
import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationImplicitRequestAuthenticationToken;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;

class OAuth2TokenCustomizerTest {

  private final OAuth2TokenCustomizer customizer = new OAuth2TokenCustomizer();

  @AfterEach
  void clearContext() {
    ApplicationContextHolder.resetContext();
  }

  @Test
  void appliesTheConfiguredIdTokenTimeToLive() {
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getConfig())
        .thenReturn(
            Map.of(
                OidcProtocolConfig.class.getName(),
                OidcProtocolConfig.builder()
                    .appId("app-id")
                    .appName("App")
                    .clientId("client-id")
                    .clientSecret("client-secret")
                    .appCode("app-code")
                    .appTemplate("oidc")
                    .idTokenTimeToLive(Duration.ofMinutes(5))
                    .build()));
    ApplicationContextHolder.setContext(applicationContext);
    Instant issuedAt = Instant.parse("2026-01-01T00:00:00Z");
    JwtClaimsSet.Builder claims =
        JwtClaimsSet.builder().issuedAt(issuedAt).expiresAt(issuedAt.plusSeconds(1800));

    customizer.customize(context(claims, issuedAt));

    assertThat(claims.build().getExpiresAt()).isEqualTo(issuedAt.plus(Duration.ofMinutes(5)));
  }

  @Test
  void keepsTheGeneratorExpiryWhenNoIdTokenTimeToLiveIsConfigured() {
    Instant issuedAt = Instant.parse("2026-01-01T00:00:00Z");
    JwtClaimsSet.Builder claims =
        JwtClaimsSet.builder().issuedAt(issuedAt).expiresAt(issuedAt.plusSeconds(1800));

    customizer.customize(context(claims, issuedAt));

    assertThat(claims.build().getExpiresAt()).isEqualTo(issuedAt.plusSeconds(1800));
  }

  private static JwtEncodingContext context(JwtClaimsSet.Builder claims, Instant issuedAt) {
    UserDetails user =
        new UserDetails(
            "user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    return JwtEncodingContext.with(JwsHeader.with(SignatureAlgorithm.RS256), claims)
        .principal(
            UsernamePasswordAuthenticationToken.authenticated(
                user, null, user.getAuthorities()))
        .authorizedScopes(Set.of(OidcScopes.OPENID))
        .tokenType(new OAuth2TokenType(OidcParameterNames.ID_TOKEN))
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .build();
  }

  @Test
  void addsImplicitIdTokenNonceSidAndAuthTime() {
    Instant issuedAt = Instant.parse("2026-01-01T00:00:00Z");
    Instant authenticatedAt = Instant.parse("2025-12-31T23:59:00Z");
    UserDetails user =
        new UserDetails("user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    FactorGrantedAuthority factorAuthority =
        FactorGrantedAuthority.withAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY)
            .issuedAt(authenticatedAt)
            .build();
    UsernamePasswordAuthenticationToken principal =
        UsernamePasswordAuthenticationToken.authenticated(user, null, List.of(factorAuthority));
    OAuth2AuthorizationImplicitRequestAuthenticationToken authorizationGrant =
        new OAuth2AuthorizationImplicitRequestAuthenticationToken(
            "https://sso.example.com/oauth2/authorize",
            "client-id",
            principal,
            "https://app.example.com/callback",
            "state",
            Set.of(OidcScopes.OPENID),
            Set.of(OidcParameterNames.ID_TOKEN),
            null,
            Map.of(OidcParameterNames.NONCE, "nonce-value"));
    JwtClaimsSet.Builder claims =
        JwtClaimsSet.builder().issuedAt(issuedAt).expiresAt(issuedAt.plusSeconds(1800));
    JwtEncodingContext context =
        JwtEncodingContext.with(JwsHeader.with(SignatureAlgorithm.RS256), claims)
            .principal(principal)
            .authorizedScopes(Set.of(OidcScopes.OPENID))
            .tokenType(new OAuth2TokenType(OidcParameterNames.ID_TOKEN))
            .authorizationGrantType(OAuth2AuthorizationImplicitRequestAuthenticationProvider.IMPLICIT)
            .authorizationGrant(authorizationGrant)
            .put(
                SessionInformation.class,
                new SessionInformation(user, "hashed-session-id", new Date()))
            .build();

    customizer.customize(context);

    JwtClaimsSet built = claims.build();
    assertThat(built.getClaims().get(IdTokenClaimNames.NONCE)).isEqualTo("nonce-value");
    assertThat(built.getClaims().get("sid")).isEqualTo("hashed-session-id");
    assertThat(built.getClaims().get(IdTokenClaimNames.AUTH_TIME))
        .isEqualTo(Date.from(authenticatedAt));
  }
}
