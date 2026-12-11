package cn.tolim.brainid.protocol.oidc.authentication;

import static cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthenticationProviderUtils.getAuthenticatedClientElseThrowInvalidClient;
import static cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken.PASSWORD;
import static cn.tolim.brainid.support.security.authentication.AuthenticationProvider.USERNAME_PASSWORD;
import static cn.tolim.brainid.support.security.util.SecurityUtils.isPrincipalAuthenticated;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.util.*;
import java.util.function.Consumer;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AccessTokenAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContextHolder;
import org.springframework.security.oauth2.server.authorization.token.DefaultOAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;

@SuppressWarnings({"AlibabaClassNamingShouldBeCamel", "AlibabaMethodTooLong"})
public final class OAuth2AuthorizationResourceOwnerPasswordAuthenticationProvider
    extends DaoAuthenticationProvider {
  private final Log logger =
      LogFactory.getLog(OAuth2AuthorizationResourceOwnerPasswordAuthenticationProvider.class);

  private static final String ERROR_URI =
      "https://datatracker.ietf.org/doc/html/rfc6749#section-5.2";
  private static final OAuth2TokenType AUTHORIZATION_PASSWORD_TOKEN_TYPE =
      new OAuth2TokenType("password");
  private static final OAuth2TokenType ID_TOKEN_TOKEN_TYPE =
      new OAuth2TokenType(OidcParameterNames.ID_TOKEN);
  private Consumer<OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext>
      authenticationValidator =
          new OAuth2AuthorizationResourceOwnerPasswordAuthenticationValidator();

  private final OAuth2AuthorizationService authorizationService;
  private final OAuth2TokenGenerator<? extends OAuth2Token> tokenGenerator;
  private AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource =
      new WebAuthenticationDetailsSource();
  private SessionRegistry sessionRegistry;

  public OAuth2AuthorizationResourceOwnerPasswordAuthenticationProvider(
      UserDetailsService userDetailsService,
      OAuth2AuthorizationService authorizationService,
      OAuth2TokenGenerator<? extends OAuth2Token> tokenGenerator,
      PasswordEncoder passwordEncoder) {
    Assert.notNull(authorizationService, "authorizationService cannot be null");
    Assert.notNull(tokenGenerator, "tokenGenerator cannot be null");
    Assert.notNull(userDetailsService, "userDetailsService cannot be null");
    super(userDetailsService);
    Assert.notNull(passwordEncoder, "passwordEncoder cannot be null");
    this.authorizationService = authorizationService;
    this.tokenGenerator = tokenGenerator;
    setPasswordEncoder(passwordEncoder);
  }

  public void setSessionRegistry(SessionRegistry sessionRegistry) {
    Assert.notNull(sessionRegistry, "sessionRegistry cannot be null");
    this.sessionRegistry = sessionRegistry;
  }

  @SuppressWarnings("DuplicatedCode")
  @Override
  public Authentication authenticate(Authentication authentication) throws AuthenticationException {

    OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
        authorizationPasswordAuthenticationToken =
            (OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken) authentication;

    OAuth2ClientAuthenticationToken clientPrincipal =
        getAuthenticatedClientElseThrowInvalidClient(authorizationPasswordAuthenticationToken);
    RegisteredClient registeredClient = clientPrincipal.getRegisteredClient();

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.retrieved_registered_client"));
    }

    OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext authenticationContext =
        OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext.with(
                authorizationPasswordAuthenticationToken)
            .registeredClient(registeredClient)
            .build();

    this.authenticationValidator.accept(authenticationContext);

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.validated_token_request"));
    }

    Authentication principal =
        getUsernamePasswordAuthentication(authorizationPasswordAuthenticationToken);
    if (!isPrincipalAuthenticated(principal)) {
      if (this.logger.isTraceEnabled()) {
        this.logger.trace(Messages.get("log.protocol.oidc.principal_not_authenticated"));
      }

      return authorizationPasswordAuthenticationToken;
    }

    Set<String> authorizedScopes = authorizationPasswordAuthenticationToken.getScopes();
    DefaultOAuth2TokenContext.Builder tokenContextBuilder =
        DefaultOAuth2TokenContext.builder()
            .registeredClient(registeredClient)
            .principal(principal)
            .authorizationServerContext(AuthorizationServerContextHolder.getContext())
            .authorizedScopes(authorizedScopes)
            .authorizationGrantType(PASSWORD)
            .authorizationGrant(authorizationPasswordAuthenticationToken);

    OAuth2Authorization.Builder authorizationBuilder =
        OAuth2Authorization.withRegisteredClient(registeredClient)
            .principalName(principal.getName())
            .authorizationGrantType(PASSWORD)
            .authorizedScopes(authorizedScopes)
            .attribute(Principal.class.getName(), principal);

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

    if (registeredClient.getAuthorizationGrantTypes().contains(AuthorizationGrantType.REFRESH_TOKEN)
        && !clientPrincipal
            .getClientAuthenticationMethod()
            .equals(ClientAuthenticationMethod.NONE)) {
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

      refreshToken = (OAuth2RefreshToken) generatedRefreshToken;
      authorizationBuilder.refreshToken(refreshToken);
    }

    OidcIdToken idToken;
    if (authorizationPasswordAuthenticationToken.getScopes().contains(OidcScopes.OPENID)) {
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
    OAuth2Authorization authorization = authorizationBuilder.build();
    this.authorizationService.save(authorization);

    if (this.logger.isTraceEnabled()) {
      this.logger.trace(Messages.get("log.protocol.oidc.saved_authorization"));
    }

    Map<String, Object> additionalParameters = new HashMap<>(16);
    if (idToken != null) {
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
    return OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken.class.isAssignableFrom(
        authentication);
  }

  public void setAuthenticationValidator(
      Consumer<OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext>
          authenticationValidator) {
    Assert.notNull(authenticationValidator, "authenticationValidator cannot be null");
    this.authenticationValidator = authenticationValidator;
  }

  private Authentication getUsernamePasswordAuthentication(
      OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
          resourceOwnerPasswordAuthentication) {
    try {
      UsernamePasswordAuthenticationToken usernamePasswordAuthenticationToken =
          new UsernamePasswordAuthenticationToken(
              resourceOwnerPasswordAuthentication.getUsername(),
              resourceOwnerPasswordAuthentication.getPassword());
      WebAuthenticationDetails details =
          (WebAuthenticationDetails) resourceOwnerPasswordAuthentication.getDetails();
      details.setAuthenticationProvider(USERNAME_PASSWORD);
      usernamePasswordAuthenticationToken.setDetails(details);
      return super.authenticate(usernamePasswordAuthenticationToken);
    } catch (AccountStatusException ase) {

      OAuth2Error error =
          new OAuth2Error(OAuth2ErrorCodes.INVALID_GRANT, ase.getMessage(), ERROR_URI);
      throw new OAuth2AuthenticationException(error);
    } catch (BadCredentialsException e) {

      OAuth2Error error =
          new OAuth2Error(OAuth2ErrorCodes.INVALID_GRANT, e.getMessage(), ERROR_URI);
      throw new OAuth2AuthenticationException(error);
    } catch (UsernameNotFoundException e) {

      OAuth2Error error =
          new OAuth2Error(
              OAuth2ErrorCodes.INVALID_GRANT,
              Messages.get("error.protocol.oidc.username_not_found"),
              ERROR_URI);
      throw new OAuth2AuthenticationException(error);
    }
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

  @Override
  protected Authentication createSuccessAuthentication(
      Object principal, Authentication authentication, UserDetails user) {
    return super.createSuccessAuthentication(principal, authentication, user);
  }

  private static String createHash(String value) throws NoSuchAlgorithmException {
    MessageDigest md = MessageDigest.getInstance("SHA-256");
    byte[] digest = md.digest(value.getBytes(StandardCharsets.US_ASCII));
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
  }
}
