package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import org.springframework.http.HttpStatus;

public class UserNotFoundException extends BrainIdException {
  public UserNotFoundException() {
    super(
        "user_not_found_error", Messages.get("error.communal.user.not_found"), HttpStatus.UNAUTHORIZED);
  }
}
