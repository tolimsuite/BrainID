package cn.tolim.brainid.authentication.core.exception;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class IdentityProviderNotExistException extends BrainIdException {

  public IdentityProviderNotExistException() {
    super("idp_not_exist", Messages.get("error.authentication.idp.not_exist"), BAD_REQUEST);
  }
}
