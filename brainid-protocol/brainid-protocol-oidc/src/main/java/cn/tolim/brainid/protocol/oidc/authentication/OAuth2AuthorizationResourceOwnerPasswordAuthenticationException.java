package cn.tolim.brainid.protocol.oidc.authentication;

import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public class OAuth2AuthorizationResourceOwnerPasswordAuthenticationException
    extends OAuth2AuthenticationException {
  private final OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
      authorizationPasswordAuthenticationToken;

  public OAuth2AuthorizationResourceOwnerPasswordAuthenticationException(
      OAuth2Error error,
      @Nullable OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
          authorizationPasswordAuthenticationToken) {
    super(error);
    this.authorizationPasswordAuthenticationToken = authorizationPasswordAuthenticationToken;
  }

  public OAuth2AuthorizationResourceOwnerPasswordAuthenticationException(
      OAuth2Error error,
      Throwable cause,
      @Nullable OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
          authorizationCodeRequestAuthentication) {
    super(error, cause);
    this.authorizationPasswordAuthenticationToken = authorizationCodeRequestAuthentication;
  }

  @Nullable
  public OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
      getAuthorizationCodeRequestAuthentication() {
    return this.authorizationPasswordAuthenticationToken;
  }
}
