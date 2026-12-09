package cn.tolim.brainid.communal.exception.app;

import cn.tolim.brainid.support.exception.BrainIdException;

public class AppCreateCertException extends BrainIdException {

  public AppCreateCertException() {
    super("app_create_cert_error", "Failed to create application certificate", DEFAULT_STATUS);
  }
}
