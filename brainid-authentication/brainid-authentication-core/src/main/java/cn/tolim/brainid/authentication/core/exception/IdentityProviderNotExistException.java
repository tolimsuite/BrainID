package cn.tolim.brainid.authentication.core.exception;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

import cn.tolim.brainid.support.exception.BrainIdException;

public class IdentityProviderNotExistException extends BrainIdException {

  public IdentityProviderNotExistException() {
    super("idp_not_exist", "Identity provider does not exist", BAD_REQUEST);
  }
}
