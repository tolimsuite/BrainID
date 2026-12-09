package cn.tolim.brainid.identitysource.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class ApiCallException extends BrainIdException {

  public ApiCallException(String message) {
    super(message);
  }

  public ApiCallException(String message, Throwable cause) {
    super(message, cause);
  }
}
