package cn.tolim.brainid.support.exception;

import java.io.Serial;

public class NotExistException extends BrainIdException {
  @Serial private static final long serialVersionUID = 2175948631919084666L;

  public NotExistException(String message) {
    super(message);
  }

  public NotExistException(String message, Throwable cause) {
    super(message, cause);
  }
}
