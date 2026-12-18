package cn.tolim.brainid.authentication.core.authentication;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Collection;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

public class OtpAuthentication extends AbstractAuthenticationToken implements java.io.Serializable {

  @Serial private static final long serialVersionUID = -1506897701981698420L;

  private final Object principal;

  private final String recipient;

  private final String type;

  public OtpAuthentication(Object principal, String recipient, String type) {
    super(new ArrayList<>());
    this.principal = principal;
    this.recipient = recipient;
    this.type = type;
    setAuthenticated(false);
  }

  public OtpAuthentication(Object principal, String recipient, String type, boolean authenticated) {
    super(new ArrayList<>());
    this.principal = principal;
    this.recipient = recipient;
    this.type = type;
    setAuthenticated(authenticated);
  }

  public OtpAuthentication(
      Object principal,
      String recipient,
      String type,
      Collection<? extends GrantedAuthority> authorities) {
    super(AuthenticationFactorAuthorities.withFactor(authorities, type));
    this.recipient = recipient;
    this.principal = principal;
    this.type = type;

    super.setAuthenticated(true);
  }

  @Override
  public Object getCredentials() {
    return this.recipient;
  }

  @Override
  public Object getPrincipal() {
    return principal;
  }

  public String getRecipient() {
    return recipient;
  }

  public String getType() {
    return type;
  }

  @Override
  public void eraseCredentials() {
    super.eraseCredentials();
  }
}
