package cn.tolim.brainid.protocol.form.exception;

import lombok.Getter;
import org.springframework.security.core.AuthenticationException;
import org.springframework.util.Assert;

@Getter
public class FormAuthenticationException extends AuthenticationException {

  private final FormError error;

  public FormAuthenticationException(FormError error) {
    super(error.getDescription());
    this.error = error;
  }

  public FormAuthenticationException(FormError error, Throwable cause) {
    this(error, error.getDescription(), cause);
  }

  public FormAuthenticationException(FormError error, String message, Throwable cause) {
    super(message, cause);
    Assert.notNull(error, "error cannot be null");
    this.error = error;
  }
}
