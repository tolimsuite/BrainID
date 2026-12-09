package cn.tolim.brainid.authentication.core.authentication;

import java.util.ArrayList;
import org.springframework.security.authentication.AbstractAuthenticationToken;

public class IdentityProviderNotBindAuthentication extends AbstractAuthenticationToken
    implements java.io.Serializable {

  private final IdentityProviderUserDetails principal;

  public IdentityProviderNotBindAuthentication(IdentityProviderUserDetails principal) {
    super(new ArrayList<>());
    this.principal = principal;
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  @Override
  public Object getPrincipal() {
    return principal;
  }
}
