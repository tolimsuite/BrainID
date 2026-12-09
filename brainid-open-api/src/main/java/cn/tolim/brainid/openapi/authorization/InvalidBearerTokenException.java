package cn.tolim.brainid.openapi.authorization;

import org.springframework.security.core.AuthenticationException;

public class InvalidBearerTokenException extends AuthenticationException {

  public InvalidBearerTokenException(String msg, Throwable cause) {
    super(msg, cause);
  }

  public InvalidBearerTokenException(String msg) {
    super(msg);
  }
}
