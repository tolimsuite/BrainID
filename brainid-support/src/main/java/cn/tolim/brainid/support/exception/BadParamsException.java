package cn.tolim.brainid.support.exception;

import cn.tolim.brainid.support.i18n.Messages;

public class BadParamsException extends BrainIdException {

  public BadParamsException() {
    super(Messages.get("error.support.params.invalid"));
  }

  public BadParamsException(String message) {
    super(message);
  }

  public BadParamsException(String message, Throwable cause) {
    super(message, cause);
  }
}
