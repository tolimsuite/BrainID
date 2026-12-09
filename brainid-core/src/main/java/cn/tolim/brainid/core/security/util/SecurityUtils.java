package cn.tolim.brainid.core.security.util;

import org.springframework.security.authentication.event.*;

public final class SecurityUtils {

  public static final String ANONYMOUS_USER = "anonymousUser";

  private SecurityUtils() {}

  public static String getFailureMessage(AbstractAuthenticationFailureEvent event) {
    String message = "Unknown error";
    if (event instanceof AuthenticationFailureBadCredentialsEvent) {
      message = "Invalid password";
    }
    if (event instanceof AuthenticationFailureCredentialsExpiredEvent) {
      message = "Password expired";
    }
    if (event instanceof AuthenticationFailureDisabledEvent) {
      message = "Account disabled";
    }
    if (event instanceof AuthenticationFailureExpiredEvent) {
      message = "Account expired";
    }
    if (event instanceof AuthenticationFailureLockedEvent) {
      message = "Account locked";
    }
    if (event instanceof AuthenticationFailureProxyUntrustedEvent) {
      message = "Untrusted proxy";
    }
    if (event instanceof AuthenticationFailureProviderNotFoundEvent) {
      message = "Provider configuration error";
    }
    if (event instanceof AuthenticationFailureServiceExceptionEvent) {
      message = "Internal error";
    }
    return message;
  }
}
