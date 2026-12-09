package cn.tolim.brainid.support.exception;

import org.springframework.http.HttpStatus;

public class UnknownAuthenticationTypeException extends BrainIdException {

  public UnknownAuthenticationTypeException(String msg, Throwable t) {
    super(msg, t);
  }

  public UnknownAuthenticationTypeException(String msg) {
    super(msg);
  }

  public UnknownAuthenticationTypeException(String msg, HttpStatus status) {
    super(msg, status);
  }

  public UnknownAuthenticationTypeException(String error, String description, HttpStatus status) {
    super(error, description, status);
  }

  public UnknownAuthenticationTypeException(
      Throwable cause, String error, String description, HttpStatus status) {
    super(cause, error, description, status);
  }
}
