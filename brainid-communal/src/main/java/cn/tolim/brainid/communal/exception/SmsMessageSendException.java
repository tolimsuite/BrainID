package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import org.springframework.http.HttpStatus;

public class SmsMessageSendException extends BrainIdException {
  public SmsMessageSendException() {
    super(
        "message_send_error",
        Messages.get("error.communal.sms.send_failed"),
        HttpStatus.INTERNAL_SERVER_ERROR);
  }

  public SmsMessageSendException(Throwable cause) {
    super(
        cause,
        "message_send_error",
        Messages.get("error.communal.sms.send_failed"),
        HttpStatus.INTERNAL_SERVER_ERROR);
  }

  public SmsMessageSendException(String message) {
    super(message);
  }

  public SmsMessageSendException(String message, Throwable cause) {
    super(message, cause);
  }
}
