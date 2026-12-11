package cn.tolim.brainid.application.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class AppNotEnableException extends BrainIdException {
  public AppNotEnableException() {
    super("app_not_enable", Messages.get("error.application.app.not_enabled"), DEFAULT_STATUS);
  }
}
