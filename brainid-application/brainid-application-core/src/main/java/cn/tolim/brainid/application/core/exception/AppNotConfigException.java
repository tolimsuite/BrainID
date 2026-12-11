package cn.tolim.brainid.application.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class AppNotConfigException extends BrainIdException {
  public AppNotConfigException() {
    super("app_not_config", Messages.get("error.application.app.not_configured"), DEFAULT_STATUS);
  }
}
