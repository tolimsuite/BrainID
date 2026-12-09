package cn.tolim.brainid.support.security.util;

import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

  public static final String ANONYMOUS_USER = "anonymousUser";

  private static final AuthenticationTrustResolver TRUST_RESOLVER =
      new AuthenticationTrustResolverImpl();

  private SecurityUtils() {}

  public static UserDetails getCurrentUser() {
    Authentication authentication = getAuthentication();
    if (authentication != null && authentication.getPrincipal() instanceof UserDetails user) {
      return user;
    }
    return null;
  }

  public static String getCurrentUserId() {
    UserDetails user = getCurrentUser();
    return user == null ? ANONYMOUS_USER : user.getId();
  }

  public static String getCurrentUserName() {
    Authentication authentication = getAuthentication();
    if (authentication == null) {
      return ANONYMOUS_USER;
    }
    Object principal = authentication.getPrincipal();
    if (principal instanceof UserDetails user) {
      return user.getUsername();
    }
    if (principal instanceof org.springframework.security.core.userdetails.UserDetails user) {
      return user.getUsername();
    }
    if (principal instanceof String name) {
      return name;
    }
    return ANONYMOUS_USER;
  }

  public static UserType getCurrentUserType() {
    UserDetails user = getCurrentUser();
    return user == null ? null : user.getUserType();
  }

  public static Collection<? extends GrantedAuthority> getCurrentUserAuthorities() {
    Authentication authentication = getAuthentication();
    return authentication == null ? null : authentication.getAuthorities();
  }

  public static boolean isCurrentUserInRole(String authority) {
    return Optional.ofNullable(getAuthentication())
        .map(authentication ->
            authentication.getAuthorities().stream()
                .anyMatch(grantedAuthority -> grantedAuthority.getAuthority().equals(authority)))
        .orElse(false);
  }

  public static boolean isAuthenticated() {
    Authentication authentication = getAuthentication();
    return !Objects.isNull(authentication)
        && !TRUST_RESOLVER.isAnonymous(authentication)
        && authentication.isAuthenticated();
  }

  public static boolean isPrincipalAuthenticated(Authentication authentication) {
    return authentication != null
        && !AnonymousAuthenticationToken.class.isAssignableFrom(authentication.getClass())
        && authentication.isAuthenticated();
  }

  public static String getPrincipal(AbstractAuthenticationFailureEvent event) {
    Object principal = event.getAuthentication().getPrincipal();
    if (principal instanceof UserDetails user) {
      return user.getUsername();
    }
    if (principal instanceof org.springframework.security.core.userdetails.UserDetails user) {
      return user.getUsername();
    }
    return String.valueOf(principal);
  }

  public static SecurityContext getSecurityContext() {
    return SecurityContextHolder.getContext();
  }

  private static Authentication getAuthentication() {
    return SecurityContextHolder.getContext().getAuthentication();
  }
}
