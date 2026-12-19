package cn.tolim.brainid.protocol.oidc.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContext;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContextHolder;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

@SuppressWarnings({"AlibabaClassNamingShouldBeCamel", "unchecked"})
class OAuth2AuthorizationImplicitRequestAuthenticationProviderTest {

  private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
  private static final String RAW_SESSION_ID = "raw-session-id";

  private final RegisteredClientRepository clientRepository = mock(RegisteredClientRepository.class);
  private final OAuth2AuthorizationService authorizationService =
      mock(OAuth2AuthorizationService.class);
  private final OAuth2AuthorizationConsentService consentService =
      mock(OAuth2AuthorizationConsentService.class);
  private final OAuth2TokenGenerator<OAuth2Token> tokenGenerator = mock(OAuth2TokenGenerator.class);
  private final SessionRegistry sessionRegistry = mock(SessionRegistry.class);
  private final OAuth2AuthorizationImplicitRequestAuthenticationProvider provider =
      new OAuth2AuthorizationImplicitRequestAuthenticationProvider(
          clientRepository, authorizationService, consentService, tokenGenerator);

  @BeforeEach
  void setUp() {
    provider.setSessionRegistry(sessionRegistry);
  }

  @AfterEach
  void clearContext() {
    AuthorizationServerContextHolder.resetContext();
  }

  @Test
  void addsHashedSessionInformationToTheIdTokenContext() throws Exception {
    when(clientRepository.findByClientId("client-id")).thenReturn(registeredClient());
    when(sessionRegistry.getAllSessions("alice", false))
        .thenReturn(List.of(new SessionInformation("alice", RAW_SESSION_ID, new Date())));
    Jwt jwt =
        Jwt.withTokenValue("id-token")
            .header("alg", "RS256")
            .claim("sub", "alice")
            .issuedAt(NOW)
            .expiresAt(NOW.plusSeconds(300))
            .build();
    when(tokenGenerator.generate(any())).thenReturn(jwt);
    AuthorizationServerContextHolder.setContext(mock(AuthorizationServerContext.class));

    provider.authenticate(
        request(UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of())));

    ArgumentCaptor<OAuth2TokenContext> tokenContext =
        ArgumentCaptor.forClass(OAuth2TokenContext.class);
    verify(tokenGenerator).generate(tokenContext.capture());
    SessionInformation sessionInformation = tokenContext.getValue().get(SessionInformation.class);
    assertThat(sessionInformation).isNotNull();
    assertThat(sessionInformation.getSessionId()).isEqualTo(hash(RAW_SESSION_ID));
    ArgumentCaptor<OAuth2Authorization> savedAuthorization =
        ArgumentCaptor.forClass(OAuth2Authorization.class);
    verify(authorizationService).save(savedAuthorization.capture());
    OidcIdToken idToken = savedAuthorization.getValue().getToken(OidcIdToken.class).getToken();
    assertThat(idToken.getTokenValue()).isEqualTo("id-token");
  }

  private static OAuth2AuthorizationImplicitRequestAuthenticationToken request(
      Authentication principal) {
    return new OAuth2AuthorizationImplicitRequestAuthenticationToken(
        "https://sso.example.com/oauth2/authorize",
        "client-id",
        principal,
        "https://app.example.com/callback",
        "state",
        Set.of(OidcScopes.OPENID),
        Set.of(OidcParameterNames.ID_TOKEN),
        null,
        Map.of());
  }

  private static RegisteredClient registeredClient() {
    return RegisteredClient.withId("registered-client")
        .clientId("client-id")
        .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
        .authorizationGrantType(OAuth2AuthorizationImplicitRequestAuthenticationProvider.IMPLICIT)
        .redirectUri("https://app.example.com/callback")
        .scope(OidcScopes.OPENID)
        .build();
  }

  private static String hash(String value) throws Exception {
    MessageDigest md = MessageDigest.getInstance("SHA-256");
    byte[] digest = md.digest(value.getBytes(StandardCharsets.US_ASCII));
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
  }
}
