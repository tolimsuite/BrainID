package cn.tolim.brainid.identitysource.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import org.springframework.http.HttpStatus;

public class IdentitySourceNotConfiguredException extends BrainIdException {
  public IdentitySourceNotConfiguredException() {
    super(
        "identity_source_not_configured",
        Messages.get("error.identity_source.not_configured"),
        HttpStatus.BAD_REQUEST);
  }
}
