package cn.tolim.brainid.application.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class AppNotExistException extends BrainIdException {
  public AppNotExistException() {
    super("app_not_exist", "Application not found", DEFAULT_STATUS);
  }
}
