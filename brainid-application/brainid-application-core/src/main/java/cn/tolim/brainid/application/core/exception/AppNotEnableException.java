package cn.tolim.brainid.application.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class AppNotEnableException extends BrainIdException {
  public AppNotEnableException() {
    super("app_not_enable", "Application is disabled", DEFAULT_STATUS);
  }
}
