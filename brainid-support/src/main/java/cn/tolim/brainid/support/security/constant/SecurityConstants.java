package cn.tolim.brainid.support.security.constant;

import cn.tolim.brainid.support.constant.BrainIdConstants;

public final class SecurityConstants {

  public static final String FORM_LOGIN = BrainIdConstants.API_PATH + "/login";
  public static final String LOGOUT_PATH = BrainIdConstants.API_PATH + "/logout";
  public static final String LOGIN_PATH = BrainIdConstants.API_PATH + "/login";
  public static final String REQUIRE_RESET_PASSWORD = "require_reset_password";
  public static final String REQUIRE_MFA = "require_mfa";

  private SecurityConstants() {}
}
