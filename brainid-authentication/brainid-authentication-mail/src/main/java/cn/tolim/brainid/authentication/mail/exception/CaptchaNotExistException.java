package cn.tolim.brainid.authentication.mail.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class CaptchaNotExistException extends BrainIdException {
  public CaptchaNotExistException() {
    super("captcha_not_exist", "Verification code must not be blank", DEFAULT_STATUS);
  }
}
