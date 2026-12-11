package cn.tolim.brainid.identitysource.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class IdentitySourceNotExistException extends BrainIdException {
  public IdentitySourceNotExistException() {
    super(
        "identity_source_not_exist",
        Messages.get("error.identity_source.not_found"),
        DEFAULT_STATUS);
  }
}
