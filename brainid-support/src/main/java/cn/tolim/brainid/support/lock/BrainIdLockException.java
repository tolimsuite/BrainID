package cn.tolim.brainid.support.lock;

public class BrainIdLockException extends RuntimeException {

  public BrainIdLockException() {
    super("The system is processing the request; please try again later.");
  }

  public BrainIdLockException(String message) {
    super(message);
  }

  public BrainIdLockException(String message, Throwable cause) {
    super(message, cause);
  }

  public BrainIdLockException(Throwable cause) {
    super(cause);
  }

  protected BrainIdLockException(
      String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
    super(message, cause, enableSuppression, writableStackTrace);
  }
}
