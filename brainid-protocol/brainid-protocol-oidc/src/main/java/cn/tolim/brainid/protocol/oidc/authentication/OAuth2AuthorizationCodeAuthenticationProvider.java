package cn.tolim.brainid.protocol.oidc.authentication;

import static cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthenticationProviderUtils.getAuthenticatedClientElseThrowInvalidClient;
import static cn.tolim.brainid.protocol.oidc.constant.OidcProtocolConstants.OIDC_PROTOCOL_CACHE_PREFIX;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.RedisLock;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.time.Duration;
import java.util.*;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AccessTokenAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContextHolder;
import org.springframework.security.oauth2.server.authorization.token.DefaultOAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

public final class OAuth2AuthorizationCodeAuthenticationProvider implements AuthenticationProvider {
  private static final String ERROR_URI =
      "https://datatracker.ietf.org/doc/html/rfc6749#section-5.2";
  private static final OAuth2TokenType AUTHORIZATION_CODE_TOKEN_TYPE =
      new OAuth2TokenType(OAuth2ParameterNames.CODE);
  private static final OAuth2TokenType ID_TOKEN_TOKEN_TYPE =
      new OAuth2TokenType(OidcParameterNames.ID_TOKEN);
  private static final Duration AUTHORIZATION_CODE_EXCHANGE_LEASE = Duration.ofSeconds(30);
  private static final String AUTHORIZATION_CODE_EXCHANGE_LOCK_PREFIX =
      OIDC_PROTOCOL_CACHE_PREFIX + "authorization_code_exchange_lock:";
  private final Log logger = LogFactory.getLog(getClass());
  private final OAuth2AuthorizationService authorizationService;
  private final OAuth2TokenGenerator<? extends OAuth2Token> tokenGenerator;
  private final RedisLock redisLock;
  private SessionRegistry sessionRegistry;

  public OAuth2AuthorizationCodeAuthenticationProvider(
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
    OAuth2AuthorizationCodeAuthenticationToken authorizationCodeAuthentication =
        (OAuth2AuthorizationCodeAuthenticationToken) authentication;

    OAuth2ClientAuthenticationToken clientPrincipal =
        getAuthenticatedClientElseThrowInvalidClient(authorizationCodeAuthentication);
    RegisteredClient registeredClient = clientPrincipal.getRegisteredClient();

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.retrieved_registered_client"));
    }

    String lockKey =
        AUTHORIZATION_CODE_EXCHANGE_LOCK_PREFIX
            + RedisOAuth2AuthorizationService.generateKey(
                authorizationCodeAuthentication.getCode());
    String lockToken = redisLock.tryLock(lockKey, AUTHORIZATION_CODE_EXCHANGE_LEASE);
    if (lockToken == null) {
      throw invalidAuthorizationCode();
    }
    try {
      return exchange(authorizationCodeAuthentication, clientPrincipal, registeredClient);
    } finally {
      redisLock.unlock(lockKey, lockToken);
    }
  }

  private Authentication exchange(
      OAuth2AuthorizationCodeAuthenticationToken authorizationCodeAuthentication,
      OAuth2ClientAuthenticationToken clientPrincipal,
      RegisteredClient registeredClient) {
    OAuth2Authorization authorization =
        this.authorizationService.findByToken(
            authorizationCodeAuthentication.getCode(), AUTHORIZATION_CODE_TOKEN_TYPE);
    if (authorization == null) {
      throw new OAuth2AuthenticationException(OAuth2ErrorCodes.INVALID_GRANT);
    }

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.retrieved_authorization_with_code"));
    }

    OAuth2Authorization.Token<OAuth2AuthorizationCode> authorizationCode =
        authorization.getToken(OAuth2AuthorizationCode.class);

    OAuth2AuthorizationRequest authorizationRequest =
        authorization.getAttribute(OAuth2AuthorizationRequest.class.getName());

    if (!registeredClient.getClientId().equals(authorizationRequest.getClientId())) {
      if (!authorizationCode.isInvalidated()) {

        authorization =
            OAuth2AuthenticationProviderUtils.invalidate(
                authorization, authorizationCode.getToken());
        this.authorizationService.save(authorization);
        if (this.logger.isWarnEnabled()) {
          this.logger.warn(
              Messages.get(
                  "log.protocol.oidc.invalidated_authorization_code", registeredClient.getId()));
        }
      }
      OAuth2Error error =
          new OAuth2Error(
              OAuth2ErrorCodes.INVALID_GRANT,
              Messages.get("error.protocol.oidc.authorization_code_invalid"),
              ERROR_URI);
      throw new OAuth2AuthenticationException(error);
    }

    if (StringUtils.hasText(authorizationRequest.getRedirectUri())
        && !authorizationRequest
            .getRedirectUri()
            .equals(authorizationCodeAuthentication.getRedirectUri())) {
      if (this.logger.isWarnEnabled()) {
        this.logger.warn(
            Messages.get(
                "log.protocol.oidc.invalidated_redirect_uri", registeredClient.getId()));
      }
      OAuth2Error error =
          new OAuth2Error(
              OAuth2ErrorCodes.INVALID_GRANT,
              Messages.get("error.protocol.oidc.redirect_uri_mismatch"),
              ERROR_URI);
      throw new OAuth2AuthenticationException(error);
    }

    if (!authorizationCode.isActive()) {
      if (authorizationCode.isInvalidated()) {
        OAuth2Authorization.Token<? extends OAuth2Token> token =
            authorization.getRefreshToken() != null
                ? authorization.getRefreshToken()
                : authorization.getAccessToken();
        if (token != null) {

          authorization =
              OAuth2AuthenticationProviderUtils.invalidate(authorization, token.getToken());
          this.authorizationService.save(authorization);
          if (this.logger.isWarnEnabled()) {
            this.logger.warn(
                Messages.get(
                    "log.protocol.oidc.invalidated_authorization_tokens",
                    registeredClient.getId()));
          }
        }
      }
      OAuth2Error error =
          new OAuth2Error(
              OAuth2ErrorCodes.INVALID_GRANT,
              Messages.get("error.protocol.oidc.authorization_code_invalid"),
              ERROR_URI);
      throw new OAuth2AuthenticationException(error);
    }

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.validated_token_request"));
    }

    Authentication principal = authorization.getAttribute(Principal.class.getName());

    DefaultOAuth2TokenContext.Builder tokenContextBuilder =
        DefaultOAuth2TokenContext.builder()
            .registeredClient(registeredClient)
            .principal(principal)
            .authorizationServerContext(AuthorizationServerContextHolder.getContext())
            .authorization(authorization)
            .authorizedScopes(authorization.getAuthorizedScopes())
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .authorizationGrant(authorizationCodeAuthentication);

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
          metadata ->
              metadata.put(
                  OAuth2Authorization.Token.CLAIMS_METADATA_NAME,
                  ((ClaimAccessor) generatedAccessToken).getClaims()));
    } else {
      authorizationBuilder.accessToken(accessToken);
    }

    OAuth2RefreshToken refreshToken = null;
    if (registeredClient
        .getAuthorizationGrantTypes()
        .contains(AuthorizationGrantType.REFRESH_TOKEN)) {
      tokenContext = tokenContextBuilder.tokenType(OAuth2TokenType.REFRESH_TOKEN).build();
      OAuth2Token generatedRefreshToken = this.tokenGenerator.generate(tokenContext);
      if (generatedRefreshToken != null) {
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

        refreshToken = (OAuth2RefreshToken) generatedRefreshToken;
        authorizationBuilder.refreshToken(refreshToken);
      }
    }

    OidcIdToken idToken;
    if (authorizationRequest.getScopes().contains(OidcScopes.OPENID)) {
      SessionInformation sessionInformation = getSessionInformation(principal);
      if (sessionInformation != null) {
        try {

          sessionInformation =
              new SessionInformation(
                  sessionInformation.getPrincipal(),
                  createHash(sessionInformation.getSessionId()),
                  sessionInformation.getLastRequest());
        } catch (NoSuchAlgorithmException ex) {
          OAuth2Error error =
              new OAuth2Error(
                  OAuth2ErrorCodes.SERVER_ERROR,
                  Messages.get("error.protocol.oidc.session_id_hash_failed"),
                  ERROR_URI);
          throw new OAuth2AuthenticationException(error);
        }
        tokenContextBuilder.put(SessionInformation.class, sessionInformation);
      }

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

    authorization =
        OAuth2AuthenticationProviderUtils.invalidate(authorization, authorizationCode.getToken());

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
        registeredClient, clientPrincipal, accessToken, refreshToken, additionalParameters);
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return OAuth2AuthorizationCodeAuthenticationToken.class.isAssignableFrom(authentication);
  }

  public void setSessionRegistry(SessionRegistry sessionRegistry) {
    Assert.notNull(sessionRegistry, "sessionRegistry cannot be null");
    this.sessionRegistry = sessionRegistry;
  }

  private SessionInformation getSessionInformation(Authentication principal) {
    SessionInformation sessionInformation = null;
    if (this.sessionRegistry != null) {
      List<SessionInformation> sessions =
          this.sessionRegistry.getAllSessions(principal.getPrincipal(), false);
      if (!CollectionUtils.isEmpty(sessions)) {
        sessionInformation = sessions.get(0);
        if (sessions.size() > 1) {

          sessions = new ArrayList<>(sessions);
          sessions.sort(Comparator.comparing(SessionInformation::getLastRequest));
          sessionInformation = sessions.get(sessions.size() - 1);
        }
      }
    }
    return sessionInformation;
  }

  private static String createHash(String value) throws NoSuchAlgorithmException {
    MessageDigest md = MessageDigest.getInstance("SHA-256");
    byte[] digest = md.digest(value.getBytes(StandardCharsets.US_ASCII));
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
  }

  private static OAuth2AuthenticationException invalidAuthorizationCode() {
    OAuth2Error error =
        new OAuth2Error(
            OAuth2ErrorCodes.INVALID_GRANT,
            Messages.get("error.protocol.oidc.authorization_code_invalid"),
            ERROR_URI);
    return new OAuth2AuthenticationException(error);
  }
}
