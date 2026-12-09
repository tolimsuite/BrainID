package cn.tolim.brainid.authentication.core.exception;

import org.springframework.http.HttpStatus;

public class IdentityProviderUserExistBindException extends UserBindIdentityProviderException {
  public IdentityProviderUserExistBindException() {
    super("idp_user_exist_bind", "Identity provider user is already bound", HttpStatus.BAD_REQUEST);
  }
}
