package cn.tolim.brainid.authentication.core.authentication;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;

final class AuthenticationFactorAuthorities {

  private AuthenticationFactorAuthorities() {}

  static Collection<GrantedAuthority> withFactor(
      Collection<? extends GrantedAuthority> authorities, String factor) {
    List<GrantedAuthority> combined =
        authorities == null ? new ArrayList<>() : new ArrayList<>(authorities);
    boolean hasFactor = combined.stream().anyMatch(FactorGrantedAuthority.class::isInstance);
    if (!hasFactor) {
      combined.add(FactorGrantedAuthority.fromFactor(factor.toUpperCase(Locale.ROOT)));
    }
    return combined;
  }
}
