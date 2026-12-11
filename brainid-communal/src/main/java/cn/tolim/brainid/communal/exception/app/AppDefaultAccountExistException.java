package cn.tolim.brainid.communal.exception.app;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class AppDefaultAccountExistException extends BrainIdException {

  public AppDefaultAccountExistException() {
    super(
        "app_default_account_exist",
        Messages.get("error.communal.app.default_account_exist"),
        DEFAULT_STATUS);
  }
}
