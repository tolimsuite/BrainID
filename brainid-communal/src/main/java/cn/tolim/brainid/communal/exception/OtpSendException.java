package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class OtpSendException extends BrainIdException {

  public OtpSendException(String message) {
    super("otp_send_error", message, DEFAULT_STATUS);
  }
}
