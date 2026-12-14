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

import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.lock.RedisLock;
import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AccessTokenAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContext;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContextHolder;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

@SuppressWarnings({"AlibabaClassNamingShouldBeCamel", "unchecked"})
class OAuth2AuthorizationCodeAuthenticationProviderTest {

  private static final String CLIENT_REGISTRATION_ID = "registered-client-id";
  private static final String CLIENT_ID = "client-id";
  private static final String CODE = "authorization-code";
  private static final String REDIRECT_URI = "https://app.example.com/callback";
  private static final Duration LOCK_TTL = Duration.ofSeconds(30);

  private final OAuth2AuthorizationService authorizationService =
      mock(OAuth2AuthorizationService.class);
  private final OAuth2TokenGenerator<OAuth2Token> tokenGenerator = mock(OAuth2TokenGenerator.class);
  private final RedisLock redisLock = mock(RedisLock.class);
  private final OAuth2AuthorizationCodeAuthenticationProvider provider =
      new OAuth2AuthorizationCodeAuthenticationProvider(
          authorizationService, tokenGenerator, redisLock);

  @Test
  void rejectsExchangeWhenAnotherRequestHoldsTheCodeLease() {
    when(redisLock.tryLock(anyString(), eq(LOCK_TTL))).thenReturn(null);

    assertThatThrownBy(() -> provider.authenticate(authentication()))
        .isInstanceOfSatisfying(
            OAuth2AuthenticationException.class,
            exception ->
                assertThat(exception.getError().getErrorCode())
                    .isEqualTo(OAuth2ErrorCodes.INVALID_GRANT));

    verifyNoInteractions(authorizationService, tokenGenerator);
    verify(redisLock, never()).unlock(anyString(), anyString());
  }

  @Test
  void usesAHashOfTheCodeForTheLeaseAndReleasesIt() {
    when(redisLock.tryLock(anyString(), eq(LOCK_TTL))).thenReturn("lease-token");
    when(authorizationService.findByToken(CODE, new OAuth2TokenType(OAuth2ParameterNames.CODE)))
        .thenReturn(null);

    assertThatThrownBy(() -> provider.authenticate(authentication()))
        .isInstanceOf(OAuth2AuthenticationException.class);

    ArgumentCaptor<String> lockKey = ArgumentCaptor.forClass(String.class);
    verify(redisLock).tryLock(lockKey.capture(), eq(LOCK_TTL));
    assertThat(lockKey.getValue())
        .isEqualTo(
            OIDC_PROTOCOL_CACHE_PREFIX
                + "authorization_code_exchange_lock:"
                + CryptoFacade.sha256Hex(CODE))
        .doesNotContain(CODE);
    verify(redisLock).unlock(lockKey.getValue(), "lease-token");
  }

  @Test
  void completesAValidExchangeAndReleasesTheLease() {
    RegisteredClient client = registeredClient();
    OAuth2Authorization authorization = authorization(client);
    when(redisLock.tryLock(anyString(), eq(LOCK_TTL))).thenReturn("lease-token");
    when(authorizationService.findByToken(CODE, new OAuth2TokenType(OAuth2ParameterNames.CODE)))
        .thenReturn(authorization);
    Instant now = Instant.now();
    when(tokenGenerator.generate(any()))
        .thenReturn(
            new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER,
                "access-token",
                now,
                now.plusSeconds(300),
                Set.of("read")));
    AuthorizationServerContextHolder.setContext(mock(AuthorizationServerContext.class));

    OAuth2AccessTokenAuthenticationToken result;
    try {
      result = (OAuth2AccessTokenAuthenticationToken) provider.authenticate(authentication());
    } finally {
      AuthorizationServerContextHolder.resetContext();
    }

    assertThat(result.getAccessToken().getTokenValue()).isEqualTo("access-token");
    verify(authorizationService).save(any(OAuth2Authorization.class));
    ArgumentCaptor<String> lockKey = ArgumentCaptor.forClass(String.class);
    verify(redisLock).tryLock(lockKey.capture(), eq(LOCK_TTL));
    verify(redisLock).unlock(lockKey.getValue(), "lease-token");
  }

  private static OAuth2AuthorizationCodeAuthenticationToken authentication() {
    OAuth2ClientAuthenticationToken clientPrincipal =
        new OAuth2ClientAuthenticationToken(
            registeredClient(), ClientAuthenticationMethod.NONE, null);
    return new OAuth2AuthorizationCodeAuthenticationToken(
        CODE, clientPrincipal, REDIRECT_URI, Map.of());
  }

  private static OAuth2Authorization authorization(RegisteredClient client) {
    Instant now = Instant.now();
    OAuth2AuthorizationRequest authorizationRequest =
        OAuth2AuthorizationRequest.authorizationCode()
            .authorizationUri("https://sso.example.com/oauth2/authorize")
            .clientId(CLIENT_ID)
            .redirectUri(REDIRECT_URI)
            .scopes(Set.of("read"))
            .state("state")
            .build();
    return OAuth2Authorization.withRegisteredClient(client)
        .id("authorization-id")
        .principalName("alice")
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .authorizedScopes(Set.of("read"))
        .attribute(OAuth2AuthorizationRequest.class.getName(), authorizationRequest)
        .attribute(
            Principal.class.getName(),
            UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of()))
        .token(new OAuth2AuthorizationCode(CODE, now, now.plusSeconds(300)))
        .build();
  }

  private static RegisteredClient registeredClient() {
    return RegisteredClient.withId(CLIENT_REGISTRATION_ID)
        .clientId(CLIENT_ID)
        .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .redirectUri(REDIRECT_URI)
        .scope("read")
        .build();
  }
}
