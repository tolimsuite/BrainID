package cn.tolim.brainid.communal.exception.app;

import cn.tolim.brainid.support.exception.BrainIdException;

public class AppAccountNotExistException extends BrainIdException {

  public AppAccountNotExistException() {
    super("app_account_not_exist", "Application account not found", DEFAULT_STATUS);
  }
}
