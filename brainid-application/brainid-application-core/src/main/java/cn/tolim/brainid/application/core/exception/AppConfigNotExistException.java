package cn.tolim.brainid.application.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class AppConfigNotExistException extends BrainIdException {
  public AppConfigNotExistException() {
    super(
        "app_config_not_exist",
        Messages.get("error.application.app.config_not_found"),
        DEFAULT_STATUS);
  }
}
