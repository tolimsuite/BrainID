package cn.tolim.brainid.mgt.initializer;

import cn.tolim.brainid.support.exception.BrainIdException;

public class InitializationException extends BrainIdException {

  public InitializationException(String message) {
    super(message);
  }

  public InitializationException(Throwable cause) {
    super("System initialization failed", cause);
  }
}
