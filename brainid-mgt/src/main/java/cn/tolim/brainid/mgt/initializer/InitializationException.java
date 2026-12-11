package cn.tolim.brainid.mgt.initializer;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class InitializationException extends BrainIdException {

  public InitializationException(String message) {
    super(message);
  }

  public InitializationException(Throwable cause) {
    super(Messages.get("error.mgt.initialization.failed"), cause);
  }
}
