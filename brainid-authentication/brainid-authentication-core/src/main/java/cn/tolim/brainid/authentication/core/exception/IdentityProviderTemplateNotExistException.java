package cn.tolim.brainid.authentication.core.exception;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

import cn.tolim.brainid.support.exception.BrainIdException;

public class IdentityProviderTemplateNotExistException extends BrainIdException {

  public IdentityProviderTemplateNotExistException() {
    super("idp_template_not_exist", "Identity provider template does not exist", BAD_REQUEST);
  }
}
