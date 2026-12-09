package cn.tolim.brainid.application.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class AppConfigNotExistException extends BrainIdException {
  public AppConfigNotExistException() {
    super("app_config_not_exist", "Application configuration not found", DEFAULT_STATUS);
  }
}
