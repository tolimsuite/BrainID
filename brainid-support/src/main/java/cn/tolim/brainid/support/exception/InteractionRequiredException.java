package cn.tolim.brainid.support.exception;

import org.springframework.security.core.AuthenticationException;

public class InteractionRequiredException extends AuthenticationException {
  public InteractionRequiredException(String msg) {
    super(msg);
  }
}
