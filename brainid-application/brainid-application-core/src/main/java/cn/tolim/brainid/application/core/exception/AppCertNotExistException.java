package cn.tolim.brainid.application.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class AppCertNotExistException extends BrainIdException {
  public AppCertNotExistException() {
    super(Messages.get("error.application.app.cert_not_found"));
  }
}
