package cn.tolim.brainid.support.exception;

import java.io.Serial;

public class NotActivatedException extends BrainIdException {
  @Serial private static final long serialVersionUID = -7627515486912001340L;

  public NotActivatedException(String message) {
    super(message);
  }

  public NotActivatedException(String message, Throwable cause) {
    super(message, cause);
  }
}
