package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import org.springframework.http.HttpStatus;

public class UserGroupNotExistException extends BrainIdException {

  public UserGroupNotExistException() {
    this("User group not found");
  }

  public UserGroupNotExistException(String message) {
    super("user_group_not_exist", message, HttpStatus.BAD_REQUEST);
  }
}
