package cn.tolim.brainid.protocol.oidc.authentication;

import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.OIDC_PROTOCOL_CACHE_PREFIX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.support.lock.RedisLock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2RefreshTokenAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

@SuppressWarnings({"AlibabaClassNamingShouldBeCamel", "unchecked"})
class OAuth2RefreshTokenAuthenticationProviderTest {

  private static final String CLIENT_REGISTRATION_ID = "registered-client-id";
  private static final String CLIENT_ID = "client-id";
  private static final String STORED_REFRESH_TOKEN = "stored-refresh-token";
  private static final String PRESENTED_REFRESH_TOKEN = "presented-refresh-token";

  private final OAuth2AuthorizationService authorizationService =
      mock(OAuth2AuthorizationService.class);
  private final OAuth2TokenGenerator<OAuth2Token> tokenGenerator = mock(OAuth2TokenGenerator.class);
  private final RedisLock redisLock = mock(RedisLock.class);
  private final OAuth2RefreshTokenAuthenticationProvider provider =
      new OAuth2RefreshTokenAuthenticationProvider(authorizationService, tokenGenerator, redisLock);

  @BeforeEach
  void setUp() {
    when(redisLock.tryLock(anyString(), any(Duration.class))).thenReturn("lease-token");
  }

  @Test
  void rejectsRefreshTokenThatDoesNotMatchTheAuthorization() {
    RegisteredClient client = registeredClient();
    OAuth2ClientAuthenticationToken clientPrincipal =
        new OAuth2ClientAuthenticationToken(client, ClientAuthenticationMethod.NONE, null);
    OAuth2RefreshTokenAuthenticationToken authentication =
        new OAuth2RefreshTokenAuthenticationToken(
            PRESENTED_REFRESH_TOKEN, clientPrincipal, Set.of(), Map.of());
    when(authorizationService.findByToken(
            PRESENTED_REFRESH_TOKEN, OAuth2TokenType.REFRESH_TOKEN))
        .thenReturn(authorization(client));

    assertThatThrownBy(() -> provider.authenticate(authentication))
        .isInstanceOfSatisfying(
            OAuth2AuthenticationException.class,
            exception ->
                assertThat(exception.getError().getErrorCode())
                    .isEqualTo(OAuth2ErrorCodes.INVALID_GRANT));

    verifyNoInteractions(tokenGenerator);
  }

  @Test
  void rejectsConcurrentRefreshWhileAnotherRequestHoldsTheLease() {
    RegisteredClient client = registeredClient();
    OAuth2ClientAuthenticationToken clientPrincipal =
        new OAuth2ClientAuthenticationToken(client, ClientAuthenticationMethod.NONE, null);
    OAuth2RefreshTokenAuthenticationToken authentication =
        new OAuth2RefreshTokenAuthenticationToken(
            PRESENTED_REFRESH_TOKEN, clientPrincipal, Set.of(), Map.of());
    when(redisLock.tryLock(anyString(), any(Duration.class))).thenReturn(null);

    assertThatThrownBy(() -> provider.authenticate(authentication))
        .isInstanceOfSatisfying(
            OAuth2AuthenticationException.class,
            exception ->
                assertThat(exception.getError().getErrorCode())
                    .isEqualTo(OAuth2ErrorCodes.INVALID_GRANT));

    verifyNoInteractions(authorizationService, tokenGenerator);
    verify(redisLock, never()).unlock(anyString(), anyString());
  }

  @Test
  void hashesTheRefreshTokenForTheLeaseAndReleasesIt() {
    RegisteredClient client = registeredClient();
    OAuth2ClientAuthenticationToken clientPrincipal =
        new OAuth2ClientAuthenticationToken(client, ClientAuthenticationMethod.NONE, null);
    OAuth2RefreshTokenAuthenticationToken authentication =
        new OAuth2RefreshTokenAuthenticationToken(
            PRESENTED_REFRESH_TOKEN, clientPrincipal, Set.of(), Map.of());

    assertThatThrownBy(() -> provider.authenticate(authentication))
        .isInstanceOf(OAuth2AuthenticationException.class);

    ArgumentCaptor<String> lockKey = ArgumentCaptor.forClass(String.class);
    verify(redisLock).tryLock(lockKey.capture(), eq(Duration.ofSeconds(30)));
    assertThat(lockKey.getValue())
        .isEqualTo(
            OIDC_PROTOCOL_CACHE_PREFIX
                + "refresh_token_exchange_lock:"
                + RedisOAuth2AuthorizationService.generateKey(PRESENTED_REFRESH_TOKEN))
        .doesNotContain(PRESENTED_REFRESH_TOKEN);
    verify(redisLock).unlock(lockKey.getValue(), "lease-token");
  }

  private static OAuth2Authorization authorization(RegisteredClient client) {
    Instant now = Instant.now();
    return OAuth2Authorization.withRegisteredClient(client)
        .id("authorization-id")
        .principalName("alice")
        .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
        .refreshToken(new OAuth2RefreshToken(STORED_REFRESH_TOKEN, now, now.plusSeconds(3600)))
        .build();
  }

  private static RegisteredClient registeredClient() {
    return RegisteredClient.withId(CLIENT_REGISTRATION_ID)
        .clientId(CLIENT_ID)
        .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
        .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
        .build();
  }
}
