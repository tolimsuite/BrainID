package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import org.springframework.http.HttpStatus;

public class UserGroupExistUserException extends BrainIdException {

  public UserGroupExistUserException() {
    this("User group still has members");
  }

  public UserGroupExistUserException(String message) {
    super("user_group_exist_user", message, HttpStatus.BAD_REQUEST);
  }
}
