package cn.tolim.brainid.support.lock;

import cn.tolim.brainid.support.i18n.Messages;

public class BrainIdLockException extends RuntimeException {

  public BrainIdLockException() {
    super(Messages.get("error.support.lock.processing"));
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
