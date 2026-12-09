package cn.tolim.brainid.identitysource.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import org.springframework.http.HttpStatus;

public class IdentitySourceNotConfiguredException extends BrainIdException {
  public IdentitySourceNotConfiguredException() {
    super(
        "identity_source_not_configured",
        "Identity source is not configured",
        HttpStatus.BAD_REQUEST);
  }
}
