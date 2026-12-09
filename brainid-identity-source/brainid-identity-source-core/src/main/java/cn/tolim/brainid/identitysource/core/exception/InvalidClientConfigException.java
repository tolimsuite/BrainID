package cn.tolim.brainid.identitysource.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class InvalidClientConfigException extends BrainIdException {
  public InvalidClientConfigException(String msg, Throwable t) {
    super(msg, t);
  }

  public InvalidClientConfigException(String msg) {
    super(msg);
  }
}
