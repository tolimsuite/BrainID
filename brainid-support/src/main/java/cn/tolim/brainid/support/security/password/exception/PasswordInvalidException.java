package cn.tolim.brainid.support.security.password.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import org.springframework.http.HttpStatus;

public class PasswordInvalidException extends BrainIdException {

  public PasswordInvalidException(String message) {
    super("password_invalid", message, HttpStatus.BAD_REQUEST);
  }

  public PasswordInvalidException(String message, Throwable cause) {
    super(cause, "password_invalid", message, HttpStatus.BAD_REQUEST);
  }
}
