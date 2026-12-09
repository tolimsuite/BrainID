package cn.tolim.brainid.portal.authentication;

import cn.tolim.brainid.authentication.core.authentication.IdentityProviderNotBindAuthentication;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.core.Authentication;

public class AuthenticationTrustResolverImpl implements AuthenticationTrustResolver {
  private final AuthenticationTrustResolver delegate =
      new org.springframework.security.authentication.AuthenticationTrustResolverImpl();

  @Override
  public boolean isAnonymous(Authentication authentication) {
    return this.delegate.isAnonymous(authentication)
        || (authentication instanceof IdentityProviderNotBindAuthentication);
  }

  @Override
  public boolean isRememberMe(Authentication authentication) {
    return this.delegate.isRememberMe(authentication);
  }
}
