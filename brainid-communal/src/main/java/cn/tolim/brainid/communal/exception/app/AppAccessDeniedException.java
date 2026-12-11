package cn.tolim.brainid.communal.exception.app;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import org.springframework.http.HttpStatus;

public class AppAccessDeniedException extends BrainIdException {

  public AppAccessDeniedException() {
    super(
        "app_access_denied",
        Messages.get("error.communal.app.access_denied"),
        HttpStatus.FORBIDDEN);
  }
}
