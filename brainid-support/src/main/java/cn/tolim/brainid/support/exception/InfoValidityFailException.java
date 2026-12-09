package cn.tolim.brainid.support.exception;

import org.springframework.http.HttpStatus;

public class InfoValidityFailException extends BrainIdException {

  public InfoValidityFailException(String msg, Throwable t) {
    super(msg, t);
  }

  public InfoValidityFailException(String msg) {
    super(msg);
  }

  public InfoValidityFailException(String msg, HttpStatus status) {
    super(msg, status);
  }

  public InfoValidityFailException(String error, String description, HttpStatus status) {
    super(error, description, status);
  }

  public InfoValidityFailException(
      Throwable cause, String error, String description, HttpStatus status) {
    super(cause, error, description, status);
  }
}
