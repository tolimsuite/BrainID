package cn.tolim.brainid.authentication.core.authentication;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import java.io.Serial;
import java.util.Collection;
import lombok.Getter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

public class IdentityProviderAuthentication extends AbstractAuthenticationToken
    implements java.io.Serializable {

  @Serial private static final long serialVersionUID = -1506897701981698420L;

  private final Object principal;

  @Getter private final IdentityProviderType providerType;

  @Getter private final String providerId;

  public IdentityProviderAuthentication(
      Object principal,
      IdentityProviderType providerType,
      String providerId,
      Collection<? extends GrantedAuthority> authorities) {
    super(AuthenticationFactorAuthorities.withFactor(authorities, providerType.value()));
    this.principal = principal;
    this.providerId = providerId;
    this.providerType = providerType;
    super.setAuthenticated(true);
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  @Override
  public Object getPrincipal() {
    return this.principal;
  }

  @Override
  public Collection<GrantedAuthority> getAuthorities() {
    return super.getAuthorities();
  }

  @Override
  public void eraseCredentials() {
    super.eraseCredentials();
  }
}
