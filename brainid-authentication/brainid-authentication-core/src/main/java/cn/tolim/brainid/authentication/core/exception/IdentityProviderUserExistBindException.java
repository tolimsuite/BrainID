package cn.tolim.brainid.authentication.core.exception;

import cn.tolim.brainid.support.i18n.Messages;
import org.springframework.http.HttpStatus;

public class IdentityProviderUserExistBindException extends UserBindIdentityProviderException {
  public IdentityProviderUserExistBindException() {
    super(
        "idp_user_exist_bind",
        Messages.get("error.authentication.idp_user.exist_bind"),
        HttpStatus.BAD_REQUEST);
  }
}
