package cn.tolim.brainid.support.exception;

public class UserNotBoundException extends BrainIdException {

  public UserNotBoundException(String message) {
    super(message);
  }

  public UserNotBoundException(String message, Throwable cause) {
    super(message, cause);
  }
}
