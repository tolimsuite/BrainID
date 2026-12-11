package cn.tolim.brainid.authentication.sms.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class PhoneNotExistException extends BrainIdException {
  public PhoneNotExistException() {
    super(
        "phone_not_exist",
        Messages.get("error.authentication.sms.phone_not_exist"),
        DEFAULT_STATUS);
  }
}
