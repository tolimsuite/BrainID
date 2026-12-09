package cn.tolim.brainid.authentication.sms.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class PhoneNotExistException extends BrainIdException {
  public PhoneNotExistException() {
    super("phone_not_exist", "Phone number must not be blank", DEFAULT_STATUS);
  }
}
