package cn.tolim.brainid.authentication.mail.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class CaptchaNotExistException extends BrainIdException {
  public CaptchaNotExistException() {
    super(
        "captcha_not_exist",
        Messages.get("error.authentication.captcha.not_exist"),
        DEFAULT_STATUS);
  }
}
