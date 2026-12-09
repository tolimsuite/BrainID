package cn.tolim.brainid.protocol.jwt.exception;

import java.io.Serial;
import java.io.Serializable;
import org.springframework.util.Assert;

public class JwtError implements Serializable {

  @Serial private static final long serialVersionUID = 1L;

  private final String errorCode;

  private final String description;

  private final String uri;

  public JwtError(String errorCode) {
    this(errorCode, null);
  }

  public JwtError(String errorCode, String description) {
    this(errorCode, description, null);
  }

  public JwtError(String errorCode, String description, String uri) {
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

  public String getUri() {
    return uri;
  }

  @Override
  public String toString() {
    return "["
        + this.getErrorCode()
        + "] "
        + ((this.getDescription() != null) ? this.getDescription() : "");
  }
}
