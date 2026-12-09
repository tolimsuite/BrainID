package cn.tolim.brainid.authentication.mail.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class MailNotExistException extends BrainIdException {
  public MailNotExistException() {
    super("mail_not_exist", "Email must not be blank", DEFAULT_STATUS);
  }
}
