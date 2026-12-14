package cn.tolim.brainid.communal.exception.app;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import org.springframework.http.HttpStatus;

public class AppAccountNotExistException extends BrainIdException {

  public AppAccountNotExistException() {
    super(
        "app_account_not_exist",
        Messages.get("error.communal.app.account_not_exist"),
        HttpStatus.NOT_FOUND);
  }
}
