package cn.tolim.brainid.protocol.oidc.authentication;

import static cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthenticationProviderUtils.getAuthenticatedClientElseThrowInvalidClient;
import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.OIDC_PROTOCOL_CACHE_PREFIX;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.RedisLock;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.Principal;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClaimAccessor;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AccessTokenAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2RefreshTokenAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContextHolder;
import org.springframework.security.oauth2.server.authorization.token.DefaultOAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import org.springframework.util.Assert;

public final class OAuth2RefreshTokenAuthenticationProvider implements AuthenticationProvider {
  private static final String ERROR_URI =
      "https://datatracker.ietf.org/doc/html/rfc6749#section-5.2";
  private static final OAuth2TokenType ID_TOKEN_TOKEN_TYPE =
      new OAuth2TokenType(OidcParameterNames.ID_TOKEN);
  private static final Duration REFRESH_TOKEN_EXCHANGE_LEASE = Duration.ofSeconds(30);
  private static final String REFRESH_TOKEN_EXCHANGE_LOCK_PREFIX =
      OIDC_PROTOCOL_CACHE_PREFIX + "refresh_token_exchange_lock:";
  private final Log logger = LogFactory.getLog(getClass());
  private final OAuth2AuthorizationService authorizationService;
  private final OAuth2TokenGenerator<? extends OAuth2Token> tokenGenerator;
  private final RedisLock redisLock;

  public OAuth2RefreshTokenAuthenticationProvider(
      OAuth2AuthorizationService authorizationService,
      OAuth2TokenGenerator<? extends OAuth2Token> tokenGenerator,
      RedisLock redisLock) {
    Assert.notNull(authorizationService, "authorizationService cannot be null");
    Assert.notNull(tokenGenerator, "tokenGenerator cannot be null");
    Assert.notNull(redisLock, "redisLock cannot be null");
    this.authorizationService = authorizationService;
    this.tokenGenerator = tokenGenerator;
    this.redisLock = redisLock;
  }

  @Override
  public Authentication authenticate(Authentication authentication) throws AuthenticationException {
    OAuth2RefreshTokenAuthenticationToken refreshTokenAuthentication =
        (OAuth2RefreshTokenAuthenticationToken) authentication;

    OAuth2ClientAuthenticationToken clientPrincipal =
        getAuthenticatedClientElseThrowInvalidClient(refreshTokenAuthentication);
    RegisteredClient registeredClient = clientPrincipal.getRegisteredClient();

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.retrieved_registered_client"));
    }

    String lockKey =
        REFRESH_TOKEN_EXCHANGE_LOCK_PREFIX
            + RedisOAuth2AuthorizationService.generateKey(
                refreshTokenAuthentication.getRefreshToken());
    String lockToken = this.redisLock.tryLock(lockKey, REFRESH_TOKEN_EXCHANGE_LEASE);
    if (lockToken == null) {
      throw new OAuth2AuthenticationException(
          new OAuth2Error(
              OAuth2ErrorCodes.INVALID_GRANT,
              Messages.get("error.protocol.oidc.refresh_token_invalid_or_expired"),
              ERROR_URI));
    }
    try {
      return exchange(refreshTokenAuthentication, clientPrincipal, registeredClient);
    } finally {
      this.redisLock.unlock(lockKey, lockToken);
    }
  }

  private Authentication exchange(
      OAuth2RefreshTokenAuthenticationToken refreshTokenAuthentication,
      OAuth2ClientAuthenticationToken clientPrincipal,
      RegisteredClient registeredClient) {
    OAuth2Authorization authorization =
        this.authorizationService.findByToken(
            refreshTokenAuthentication.getRefreshToken(), OAuth2TokenType.REFRESH_TOKEN);
    if (authorization == null) {
      if (this.logger.isTraceEnabled()) {
        this.logger.trace(Messages.get("log.protocol.oidc.refresh_token_invalid"));
      }
      OAuth2Error error =
          new OAuth2Error(
              OAuth2ErrorCodes.INVALID_GRANT,
              Messages.get("error.protocol.oidc.refresh_token_invalid_or_expired"),
              ERROR_URI);
      throw new OAuth2AuthenticationException(error);
    }

    OAuth2Authorization.Token<OAuth2RefreshToken> refreshToken = authorization.getRefreshToken();
    if (refreshToken == null
        || !matches(
            refreshTokenAuthentication.getRefreshToken(),
            refreshToken.getToken().getTokenValue())) {
      if (this.logger.isTraceEnabled()) {
        this.logger.trace(Messages.get("log.protocol.oidc.refresh_token_invalid"));
      }
      OAuth2Error error =
          new OAuth2Error(
              OAuth2ErrorCodes.INVALID_GRANT,
              Messages.get("error.protocol.oidc.refresh_token_invalid_or_expired"),
              ERROR_URI);
      throw new OAuth2AuthenticationException(error);
    }

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(
          Messages.get("log.protocol.oidc.retrieved_authorization_with_refresh_token"));
    }

    if (!registeredClient.getId().equals(authorization.getRegisteredClientId())) {
      throw new OAuth2AuthenticationException(OAuth2ErrorCodes.INVALID_GRANT);
    }

    if (!registeredClient
        .getAuthorizationGrantTypes()
        .contains(AuthorizationGrantType.REFRESH_TOKEN)) {
      if (this.logger.isTraceEnabled()) {
        this.logger.warn(
            Messages.get(
                "log.protocol.oidc.invalid_grant_type", registeredClient.getId()));
      }
      throw new OAuth2AuthenticationException(OAuth2ErrorCodes.UNAUTHORIZED_CLIENT);
    }

    if (!refreshToken.isActive()) {

      if (this.logger.isTraceEnabled()) {
        this.logger.trace(Messages.get("log.protocol.oidc.refresh_token_expired"));
      }
      OAuth2Error error =
          new OAuth2Error(
              OAuth2ErrorCodes.INVALID_GRANT,
              Messages.get("error.protocol.oidc.refresh_token_invalid_or_expired"),
              ERROR_URI);
      throw new OAuth2AuthenticationException(error);
    }

    Set<String> scopes = refreshTokenAuthentication.getScopes();
    Set<String> authorizedScopes = authorization.getAuthorizedScopes();
    if (!authorizedScopes.containsAll(scopes)) {
      throw new OAuth2AuthenticationException(OAuth2ErrorCodes.INVALID_SCOPE);
    }

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.validated_token_request"));
    }

    if (scopes.isEmpty()) {
      scopes = authorizedScopes;
    }

    DefaultOAuth2TokenContext.Builder tokenContextBuilder =
        DefaultOAuth2TokenContext.builder()
            .registeredClient(registeredClient)
            .principal(authorization.getAttribute(Principal.class.getName()))
            .authorizationServerContext(AuthorizationServerContextHolder.getContext())
            .authorization(authorization)
            .authorizedScopes(scopes)
            .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
            .authorizationGrant(refreshTokenAuthentication);

    OAuth2Authorization.Builder authorizationBuilder = OAuth2Authorization.from(authorization);

    OAuth2TokenContext tokenContext =
        tokenContextBuilder.tokenType(OAuth2TokenType.ACCESS_TOKEN).build();
    OAuth2Token generatedAccessToken = this.tokenGenerator.generate(tokenContext);
    if (generatedAccessToken == null) {
      OAuth2Error error =
          new OAuth2Error(
              OAuth2ErrorCodes.SERVER_ERROR,
              Messages.get("error.protocol.oidc.access_token_generation_failed"),
              ERROR_URI);
      throw new OAuth2AuthenticationException(error);
    }

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.generated_access_token"));
    }

    OAuth2AccessToken accessToken =
        new OAuth2AccessToken(
            OAuth2AccessToken.TokenType.BEARER,
            generatedAccessToken.getTokenValue(),
            generatedAccessToken.getIssuedAt(),
            generatedAccessToken.getExpiresAt(),
            tokenContext.getAuthorizedScopes());
    if (generatedAccessToken instanceof ClaimAccessor) {
      authorizationBuilder.token(
          accessToken,
          metadata -> {
            metadata.put(
                OAuth2Authorization.Token.CLAIMS_METADATA_NAME,
                ((ClaimAccessor) generatedAccessToken).getClaims());
            metadata.put(OAuth2Authorization.Token.INVALIDATED_METADATA_NAME, false);
          });
    } else {
      authorizationBuilder.accessToken(accessToken);
    }

    OAuth2RefreshToken currentRefreshToken = refreshToken.getToken();
    if (!registeredClient.getTokenSettings().isReuseRefreshTokens()) {
      tokenContext = tokenContextBuilder.tokenType(OAuth2TokenType.REFRESH_TOKEN).build();
      OAuth2Token generatedRefreshToken = this.tokenGenerator.generate(tokenContext);
      if (!(generatedRefreshToken instanceof OAuth2RefreshToken)) {
        OAuth2Error error =
            new OAuth2Error(
                OAuth2ErrorCodes.SERVER_ERROR,
                Messages.get("error.protocol.oidc.refresh_token_generation_failed"),
                ERROR_URI);
        throw new OAuth2AuthenticationException(error);
      }

      if (this.logger.isTraceEnabled()) {
        this.logger.trace(Messages.get("log.protocol.oidc.generated_refresh_token"));
      }

      currentRefreshToken = (OAuth2RefreshToken) generatedRefreshToken;
      authorizationBuilder.refreshToken(currentRefreshToken);
    }

    OidcIdToken idToken;
    if (authorizedScopes.contains(OidcScopes.OPENID)) {

      tokenContext =
          tokenContextBuilder
              .tokenType(ID_TOKEN_TOKEN_TYPE)
              .authorization(authorizationBuilder.build())
              .build();

      OAuth2Token generatedIdToken = this.tokenGenerator.generate(tokenContext);
      if (!(generatedIdToken instanceof Jwt)) {
        OAuth2Error error =
            new OAuth2Error(
                OAuth2ErrorCodes.SERVER_ERROR,
                Messages.get("error.protocol.oidc.id_token_generation_failed"),
                ERROR_URI);
        throw new OAuth2AuthenticationException(error);
      }

      if (this.logger.isTraceEnabled()) {
        this.logger.trace(Messages.get("log.protocol.oidc.generated_id_token"));
      }

      idToken =
          new OidcIdToken(
              generatedIdToken.getTokenValue(),
              generatedIdToken.getIssuedAt(),
              generatedIdToken.getExpiresAt(),
              ((Jwt) generatedIdToken).getClaims());
      authorizationBuilder.token(
          idToken,
          metadata ->
              metadata.put(OAuth2Authorization.Token.CLAIMS_METADATA_NAME, idToken.getClaims()));
    } else {
      idToken = null;
    }

    authorization = authorizationBuilder.build();

    this.authorizationService.save(authorization);

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.saved_authorization"));
    }

    Map<String, Object> additionalParameters = Collections.emptyMap();
    if (idToken != null) {
      additionalParameters = new HashMap<>();
      additionalParameters.put(OidcParameterNames.ID_TOKEN, idToken.getTokenValue());
    }

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.authenticated_token_request"));
    }

    return new OAuth2AccessTokenAuthenticationToken(
        registeredClient, clientPrincipal, accessToken, currentRefreshToken, additionalParameters);
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return OAuth2RefreshTokenAuthenticationToken.class.isAssignableFrom(authentication);
  }

  private static boolean matches(String presentedToken, String storedToken) {
    return MessageDigest.isEqual(
        presentedToken.getBytes(StandardCharsets.UTF_8),
        storedToken.getBytes(StandardCharsets.UTF_8));
  }
}
