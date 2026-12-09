package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import org.springframework.http.HttpStatus;

public class UserNotFoundException extends BrainIdException {
  public UserNotFoundException() {
    super("user_not_found_error", "User not found", HttpStatus.UNAUTHORIZED);
  }
}
