package cn.tolim.brainid.communal.exception.app;

import cn.tolim.brainid.support.exception.BrainIdException;

public class AppDefaultAccountExistException extends BrainIdException {

  public AppDefaultAccountExistException() {
    super(
        "app_default_account_exist", "Default application account already exists", DEFAULT_STATUS);
  }
}
