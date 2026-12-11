package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import org.springframework.http.HttpStatus;

public class MailMessageSendException extends BrainIdException {

  public MailMessageSendException() {
    super(
        "message_send_error",
        Messages.get("error.communal.mail.send_failed"),
        HttpStatus.INTERNAL_SERVER_ERROR);
  }

  public MailMessageSendException(Throwable cause) {
    super(
        cause,
        "message_send_error",
        Messages.get("error.communal.mail.send_failed"),
        HttpStatus.INTERNAL_SERVER_ERROR);
  }

  public MailMessageSendException(String message) {
    super(message);
  }

  public MailMessageSendException(String message, Throwable cause) {
    super(message, cause);
  }
}
