package cn.tolim.brainid.authentication.mail.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class MailNotExistException extends BrainIdException {
  public MailNotExistException() {
    super("mail_not_exist", Messages.get("error.authentication.mail.not_exist"), DEFAULT_STATUS);
  }
}
