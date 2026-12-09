package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import java.io.Serial;
import org.springframework.http.HttpStatus;

public class MailTemplateException extends BrainIdException {
  @Serial private static final long serialVersionUID = -6497956209061617684L;

  public MailTemplateException(String msg, Throwable t) {
    super(msg, t);
  }

  public MailTemplateException(String msg) {
    super(msg);
  }

  public MailTemplateException(String msg, HttpStatus status) {
    super(msg, status);
  }

  public MailTemplateException(String error, String description, HttpStatus status) {
    super(error, description, status);
  }

  public MailTemplateException(
      Throwable cause, String error, String description, HttpStatus status) {
    super(cause, error, description, status);
  }
}
