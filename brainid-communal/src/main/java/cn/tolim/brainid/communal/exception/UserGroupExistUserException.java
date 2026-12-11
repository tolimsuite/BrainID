package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import org.springframework.http.HttpStatus;

public class UserGroupExistUserException extends BrainIdException {

  public UserGroupExistUserException() {
    this(Messages.get("error.communal.user_group.exist_user"));
  }

  public UserGroupExistUserException(String message) {
    super("user_group_exist_user", message, HttpStatus.BAD_REQUEST);
  }
}
