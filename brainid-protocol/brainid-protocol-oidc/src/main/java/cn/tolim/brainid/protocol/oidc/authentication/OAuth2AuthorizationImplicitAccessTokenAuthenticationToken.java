package cn.tolim.brainid.protocol.oidc.authentication;

import java.io.Serial;
import java.util.Collections;
import java.util.Map;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.util.Assert;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public class OAuth2AuthorizationImplicitAccessTokenAuthenticationToken
    extends AbstractAuthenticationToken {

  @Serial private static final long serialVersionUID = 3310860855517523150L;

  private final RegisteredClient registeredClient;
  private final Authentication clientPrincipal;
  private final OAuth2AccessToken accessToken;

  private final Map<String, Object> additionalParameters;

  public OAuth2AuthorizationImplicitAccessTokenAuthenticationToken(
      RegisteredClient registeredClient,
      Authentication clientPrincipal,
      OAuth2AccessToken accessToken) {
    this(registeredClient, clientPrincipal, accessToken, Collections.emptyMap());
  }

  public OAuth2AuthorizationImplicitAccessTokenAuthenticationToken(
      RegisteredClient registeredClient,
      Authentication clientPrincipal,
      OAuth2AccessToken accessToken,
      Map<String, Object> additionalParameters) {
    super(Collections.emptyList());
    Assert.notNull(registeredClient, "registeredClient cannot be null");
    Assert.notNull(clientPrincipal, "clientPrincipal cannot be null");
    Assert.notNull(additionalParameters, "additionalParameters cannot be null");
    this.registeredClient = registeredClient;
    this.clientPrincipal = clientPrincipal;
    this.accessToken = accessToken;
    this.additionalParameters = additionalParameters;
  }

  @Override
  public Object getPrincipal() {
    return this.clientPrincipal;
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  public RegisteredClient getRegisteredClient() {
    return this.registeredClient;
  }

  public OAuth2AccessToken getAccessToken() {
    return this.accessToken;
  }

  public Map<String, Object> getAdditionalParameters() {
    return this.additionalParameters;
  }
}
