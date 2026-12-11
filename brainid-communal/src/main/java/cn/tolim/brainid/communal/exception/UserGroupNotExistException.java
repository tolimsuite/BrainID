package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import org.springframework.http.HttpStatus;

public class UserGroupNotExistException extends BrainIdException {

  public UserGroupNotExistException() {
    this(Messages.get("error.communal.user_group.not_exist"));
  }

  public UserGroupNotExistException(String message) {
    super("user_group_not_exist", message, HttpStatus.BAD_REQUEST);
  }
}
