package cn.tolim.brainid.communal.exception.app;

import cn.tolim.brainid.support.exception.BrainIdException;
import org.springframework.http.HttpStatus;

public class AppAccessDeniedException extends BrainIdException {

  public AppAccessDeniedException() {
    super("app_access_denied", "Application access denied", HttpStatus.FORBIDDEN);
  }
}
