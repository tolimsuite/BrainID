package cn.tolim.brainid.protocol.saml.exception;

import java.io.Serial;

public class SamlAuthenticationException extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  private final String code;

  public SamlAuthenticationException(String code, String message) {
    super(message);
    this.code = code;
  }

  public SamlAuthenticationException(String code, String message, Throwable cause) {
    super(message, cause);
    this.code = code;
  }

  public String getCode() {
    return code;
  }
}
