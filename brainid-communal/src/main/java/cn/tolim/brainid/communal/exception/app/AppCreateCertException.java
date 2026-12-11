package cn.tolim.brainid.communal.exception.app;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class AppCreateCertException extends BrainIdException {

  public AppCreateCertException() {
    super(
        "app_create_cert_error",
        Messages.get("error.communal.app.create_cert_failed"),
        DEFAULT_STATUS);
  }
}
