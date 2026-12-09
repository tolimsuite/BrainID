package cn.tolim.brainid.protocol.oidc.authentication;

import static cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken.PASSWORD;

import java.util.Set;
import java.util.function.Consumer;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.core.log.LogMessage;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;

@SuppressWarnings({"AlibabaClassNamingShouldBeCamel", "AlibabaUndefineMagicConstant"})
public final class OAuth2AuthorizationResourceOwnerPasswordAuthenticationValidator
    implements Consumer<OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext> {

  private static final Log LOGGER =
      LogFactory.getLog(OAuth2AuthorizationResourceOwnerPasswordAuthenticationValidator.class);
  private static final String ERROR_URI =
      "https://datatracker.ietf.org/doc/html/rfc6749#section-4.1.2.1";

  public static final Consumer<OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext>
      DEFAULT_SCOPE_VALIDATOR =
          OAuth2AuthorizationResourceOwnerPasswordAuthenticationValidator::validateScope;

  public static final Consumer<OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext>
      DEFAULT_GRANT_TYPE_VALIDATOR =
          OAuth2AuthorizationResourceOwnerPasswordAuthenticationValidator::validateGrantType;

  private final Consumer<OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext>
      authenticationValidator = DEFAULT_SCOPE_VALIDATOR.andThen(DEFAULT_GRANT_TYPE_VALIDATOR);

  private static void validateScope(
      OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext authenticationContext) {
    RegisteredClient registeredClient = authenticationContext.getRegisteredClient();
    OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
        authorizationPasswordAuthenticationToken = authenticationContext.getAuthentication();
    Set<String> requestedScopes = authorizationPasswordAuthenticationToken.getScopes();
    Set<String> allowedScopes = registeredClient.getScopes();
    if (!requestedScopes.isEmpty() && !allowedScopes.containsAll(requestedScopes)) {
      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug(
            LogMessage.format(
                "Invalid request: requested scope is not allowed" + " for registered client '%s'",
                registeredClient.getId()));
      }
      throwError(
          OAuth2ErrorCodes.INVALID_SCOPE,
          OAuth2ParameterNames.SCOPE,
          authorizationPasswordAuthenticationToken);
    }
  }

  private static void validateGrantType(
      OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext authenticationContext) {
    OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
        authorizationCodeRequestAuthentication = authenticationContext.getAuthentication();
    RegisteredClient registeredClient = authenticationContext.getRegisteredClient();

    if (!registeredClient.getAuthorizationGrantTypes().contains(PASSWORD)) {
      if (LOGGER.isTraceEnabled()) {
        LOGGER.warn(
            LogMessage.format(
                "Invalid request: requested grant_type is not allowed for registered client '%s'",
                registeredClient.getId()));
      }
      throwError(
          OAuth2ErrorCodes.UNAUTHORIZED_CLIENT,
          OAuth2ParameterNames.CLIENT_ID,
          authorizationCodeRequestAuthentication);
    }
  }

  private static void throwError(
      String errorCode,
      String parameterName,
      OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
          authorizationCodeRequestAuthentication) {
    OAuth2Error error =
        new OAuth2Error(errorCode, "OAuth 2.0 Parameter: " + parameterName, ERROR_URI);
    throwError(error, authorizationCodeRequestAuthentication);
  }

  private static void throwError(
      OAuth2Error error,
      OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
          authorizationPasswordAuthenticationToken) {
    authorizationPasswordAuthenticationToken.setAuthenticated(true);
    throw new OAuth2AuthorizationResourceOwnerPasswordAuthenticationException(
        error, authorizationPasswordAuthenticationToken);
  }

  @Override
  public void accept(
      OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext authenticationContext) {
    this.authenticationValidator.accept(authenticationContext);
  }
}
