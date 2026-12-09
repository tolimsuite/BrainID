package cn.tolim.brainid.protocol.form.exception;

import java.io.Serial;
import java.io.Serializable;
import org.springframework.util.Assert;

public class FormError implements Serializable {

  @Serial private static final long serialVersionUID = 1L;

  private final String errorCode;

  private final String description;

  private final String uri;

  public FormError(String errorCode) {
    this(errorCode, null, null);
  }

  public FormError(String errorCode, String description, String uri) {
    Assert.hasText(errorCode, "errorCode cannot be empty");
    this.errorCode = errorCode;
    this.description = description;
    this.uri = uri;
  }

  public final String getErrorCode() {
    return this.errorCode;
  }

  public final String getDescription() {
    return this.description;
  }

  public final String getUri() {
    return this.uri;
  }

  @Override
  public String toString() {
    return "["
        + this.getErrorCode()
        + "] "
        + ((this.getDescription() != null) ? this.getDescription() : "");
  }
}
