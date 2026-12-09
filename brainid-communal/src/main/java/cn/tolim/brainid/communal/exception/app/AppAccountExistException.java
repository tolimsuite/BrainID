package cn.tolim.brainid.communal.exception.app;

import cn.tolim.brainid.support.exception.BrainIdException;

public class AppAccountExistException extends BrainIdException {

  public AppAccountExistException() {
    super("app_account_exist", "Application account already exists", DEFAULT_STATUS);
  }
}
