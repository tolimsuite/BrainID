package cn.tolim.brainid.communal.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class OtpSendTooFrequentlyException extends BrainIdException {

  public OtpSendTooFrequentlyException(String message) {
    super(message);
  }
}
