package cn.tolim.brainid.authentication.core.exception;

import cn.tolim.brainid.support.exception.BrainIdException;
import org.springframework.http.HttpStatus;

public class UserBindIdentityProviderException extends BrainIdException {
  public static final String USER_BIND_IDP_ERROR = "user_bind_idp_error";

  public UserBindIdentityProviderException() {
    super(
        USER_BIND_IDP_ERROR,
        "Failed to bind the user to the identity provider",
        HttpStatus.FORBIDDEN);
  }

  public UserBindIdentityProviderException(String description, HttpStatus status) {
    super(USER_BIND_IDP_ERROR, description, status);
  }

  public UserBindIdentityProviderException(String error, String description, HttpStatus status) {
    super(error, description, status);
  }
}
