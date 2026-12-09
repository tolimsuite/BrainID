package cn.tolim.brainid.support.exception;

public class BadParamsException extends BrainIdException {

  public BadParamsException() {
    super("Invalid parameters");
  }

  public BadParamsException(String message) {
    super(message);
  }

  public BadParamsException(String message, Throwable cause) {
    super(message, cause);
  }
}
