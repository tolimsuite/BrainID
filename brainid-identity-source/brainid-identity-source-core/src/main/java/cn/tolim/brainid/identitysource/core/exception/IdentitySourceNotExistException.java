package cn.tolim.brainid.identitysource.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;

public class IdentitySourceNotExistException extends BrainIdException {
  public IdentitySourceNotExistException() {
    super("identity_source_not_exist", "Identity source not found", DEFAULT_STATUS);
  }
}
