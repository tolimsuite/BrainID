package cn.tolim.brainid.application.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class AppNotExistException extends BrainIdException {
  public AppNotExistException() {
    super("app_not_exist", Messages.get("error.application.app.not_found"), DEFAULT_STATUS);
  }
}
