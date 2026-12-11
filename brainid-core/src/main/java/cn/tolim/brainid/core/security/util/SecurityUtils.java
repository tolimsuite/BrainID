package cn.tolim.brainid.core.security.util;

import cn.tolim.brainid.support.i18n.Messages;
import org.springframework.security.authentication.event.*;

public final class SecurityUtils {

  public static final String ANONYMOUS_USER = "anonymousUser";

  private SecurityUtils() {}

  public static String getFailureMessage(AbstractAuthenticationFailureEvent event) {
    String message = Messages.get("error.core.authentication.unknown_error");
    if (event instanceof AuthenticationFailureBadCredentialsEvent) {
      message = Messages.get("error.core.authentication.invalid_password");
    }
    if (event instanceof AuthenticationFailureCredentialsExpiredEvent) {
      message = Messages.get("error.core.authentication.password_expired");
    }
    if (event instanceof AuthenticationFailureDisabledEvent) {
      message = Messages.get("error.core.authentication.account_disabled");
    }
    if (event instanceof AuthenticationFailureExpiredEvent) {
      message = Messages.get("error.core.authentication.account_expired");
    }
    if (event instanceof AuthenticationFailureLockedEvent) {
      message = Messages.get("error.core.authentication.account_locked");
    }
    if (event instanceof AuthenticationFailureProxyUntrustedEvent) {
      message = Messages.get("error.core.authentication.untrusted_proxy");
    }
    if (event instanceof AuthenticationFailureProviderNotFoundEvent) {
      message = Messages.get("error.core.authentication.provider_configuration_error");
    }
    if (event instanceof AuthenticationFailureServiceExceptionEvent) {
      message = Messages.get("error.core.authentication.internal_error");
    }
    return message;
  }
}
