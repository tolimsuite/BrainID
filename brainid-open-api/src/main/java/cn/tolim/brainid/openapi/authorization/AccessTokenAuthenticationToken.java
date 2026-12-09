package cn.tolim.brainid.openapi.authorization;

import java.io.Serial;
import java.util.Collections;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.util.Assert;

public class AccessTokenAuthenticationToken extends AbstractAuthenticationToken {

  @Serial private static final long serialVersionUID = -1075066894919649480L;

  private final String clientId;
  private final String token;

  public AccessTokenAuthenticationToken(String token) {
    super(Collections.emptyList());
    Assert.hasText(token, "token cannot be empty");
    this.token = token;
    this.clientId = "";
  }

  public AccessTokenAuthenticationToken(String clientId, String token, boolean authenticated) {
    super(Collections.emptyList());
    Assert.hasText(clientId, "clientId cannot be empty");
    Assert.hasText(token, "token cannot be empty");
    this.token = token;
    this.clientId = clientId;
    setAuthenticated(authenticated);
  }

  public String getToken() {
    return this.token;
  }

  public String getClientId() {
    return clientId;
  }

  @Override
  public Object getCredentials() {
    return this.getToken();
  }

  @Override
  public Object getPrincipal() {
    return this.getClientId();
  }
}
