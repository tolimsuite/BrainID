package cn.tolim.brainid.protocol.oidc.authentication;

import java.io.Serial;
import java.util.*;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.util.Assert;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public class OAuth2AuthorizationImplicitRequestAuthenticationToken
    extends AbstractAuthenticationToken {

  @Serial private static final long serialVersionUID = -5662861007848991326L;

  private final String authorizationUri;
  private final String clientId;
  private final Authentication principal;
  private final String redirectUri;
  private final String state;
  private final Set<String> scopes;

  private final Set<String> responseTypes;
  private final String responseMode;
  private final Map<String, Object> additionalParameters;

  public OAuth2AuthorizationImplicitRequestAuthenticationToken(
      String authorizationUri,
      String clientId,
      Authentication principal,
      @Nullable String redirectUri,
      @Nullable String state,
      @Nullable Set<String> scopes,
      Set<String> responseTypes,
      String responseMode,
      @Nullable Map<String, Object> additionalParameters) {
    super(Collections.emptyList());
    Assert.hasText(authorizationUri, "authorizationUri cannot be empty");
    Assert.hasText(clientId, "clientId cannot be empty");
    Assert.notNull(principal, "principal cannot be null");
    this.authorizationUri = authorizationUri;
    this.clientId = clientId;
    this.principal = principal;
    this.redirectUri = redirectUri;
    this.state = state;
    this.scopes =
        Collections.unmodifiableSet(
            scopes != null ? new HashSet<>(scopes) : Collections.emptySet());
    this.responseTypes =
        Collections.unmodifiableSet(
            responseTypes != null ? new HashSet<>(responseTypes) : Collections.emptySet());
    this.responseMode = responseMode;
    this.additionalParameters =
        Collections.unmodifiableMap(
            additionalParameters != null
                ? new HashMap<>(additionalParameters)
                : Collections.emptyMap());
  }

  public OAuth2AuthorizationImplicitRequestAuthenticationToken(
      String authorizationUri,
      String clientId,
      Authentication principal,
      @Nullable String redirectUri,
      @Nullable String state,
      @Nullable Set<String> scopes,
      Set<String> responseTypes,
      String responseMode) {
    super(Collections.emptyList());
    Assert.hasText(authorizationUri, "authorizationUri cannot be empty");
    Assert.hasText(clientId, "clientId cannot be empty");
    Assert.notNull(principal, "principal cannot be null");
    this.authorizationUri = authorizationUri;
    this.clientId = clientId;
    this.principal = principal;
    this.redirectUri = redirectUri;
    this.state = state;
    this.scopes =
        Collections.unmodifiableSet(
            scopes != null ? new HashSet<>(scopes) : Collections.emptySet());
    this.responseTypes =
        Collections.unmodifiableSet(
            scopes != null ? new HashSet<>(responseTypes) : Collections.emptySet());
    this.responseMode = responseMode;
    this.additionalParameters = Collections.emptyMap();
    setAuthenticated(true);
  }

  @Override
  public Object getPrincipal() {
    return this.principal;
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  public String getAuthorizationUri() {
    return this.authorizationUri;
  }

  public String getClientId() {
    return this.clientId;
  }

  @Nullable
  public String getRedirectUri() {
    return this.redirectUri;
  }

  @Nullable
  public String getState() {
    return this.state;
  }

  public Set<String> getScopes() {
    return this.scopes;
  }

  public Map<String, Object> getAdditionalParameters() {
    return this.additionalParameters;
  }

  public Set<String> getResponseTypes() {
    return responseTypes;
  }

  public String getResponseMode() {
    return responseMode;
  }
}
