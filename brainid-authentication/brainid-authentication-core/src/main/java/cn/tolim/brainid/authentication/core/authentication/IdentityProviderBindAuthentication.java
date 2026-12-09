package cn.tolim.brainid.authentication.core.authentication;

import java.io.Serial;
import java.util.ArrayList;
import lombok.Getter;
import org.springframework.security.authentication.AbstractAuthenticationToken;

@Getter
public class IdentityProviderBindAuthentication extends AbstractAuthenticationToken
    implements java.io.Serializable {

  @Serial private static final long serialVersionUID = -1506897701981698420L;

  private final String username;

  private final String password;

  public IdentityProviderBindAuthentication(String username, String password) {
    super(new ArrayList<>());
    this.username = username;
    this.password = password;
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  @Override
  public Object getPrincipal() {
    return username;
  }
}
