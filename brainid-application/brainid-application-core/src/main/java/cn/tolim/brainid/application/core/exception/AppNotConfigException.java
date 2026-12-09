package cn.tolim.brainid.application.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class AppNotConfigException extends BrainIdException {
  public AppNotConfigException() {
    super("app_not_config", "Application is not configured", DEFAULT_STATUS);
  }
}
