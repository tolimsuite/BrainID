package cn.tolim.brainid.communal.exception.app;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class AppAccountExistException extends BrainIdException {

  public AppAccountExistException() {
    super(
        "app_account_exist", Messages.get("error.communal.app.account_exist"), DEFAULT_STATUS);
  }
}
