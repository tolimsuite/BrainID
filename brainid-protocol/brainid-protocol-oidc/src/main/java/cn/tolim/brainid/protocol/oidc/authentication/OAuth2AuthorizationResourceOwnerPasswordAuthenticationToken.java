package cn.tolim.brainid.protocol.oidc.authentication;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationGrantAuthenticationToken;
import org.springframework.util.Assert;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public class OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken
    extends OAuth2AuthorizationGrantAuthenticationToken {

  public static final AuthorizationGrantType PASSWORD = new AuthorizationGrantType("password");

  private final String username;
  private final String password;
  private final Set<String> scopes;

  public OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken(
      String username,
      @Nullable String password,
      Set<String> scopes,
      Authentication clientPrincipal,
      @Nullable Map<String, Object> additionalParameters) {
    super(PASSWORD, clientPrincipal, additionalParameters);
    Assert.hasText(username, "username cannot be empty");
    Assert.hasText(password, "password cannot be empty");
    this.username = username;
    this.password = password;
    this.scopes =
        Collections.unmodifiableSet(
            scopes != null ? new HashSet<>(scopes) : Collections.emptySet());
  }

  public String getUsername() {
    return this.username;
  }

  @Nullable
  public String getPassword() {
    return this.password;
  }

  public Set<String> getScopes() {
    return scopes;
  }

  public Object getClientPrincipal() {
    return super.getPrincipal();
  }
}
