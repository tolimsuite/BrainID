package cn.tolim.brainid.application.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class AppCertNotExistException extends BrainIdException {
  public AppCertNotExistException() {
    super("Application certificate not found");
  }
}
