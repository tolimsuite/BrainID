package cn.tolim.brainid.auth.constant;

import static cn.tolim.brainid.support.constant.BrainIdConstants.API_PATH;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGIN_PATH;

public final class AuthConstants {

  public static final String ACCOUNT_PATH = API_PATH + "/account";

  public static final String PREPARE_FORGET_PASSWORD = "/prepare_forget_password";

  public static final String FORGET_PASSWORD = "/forget_password";

  public static final String FORGET_PASSWORD_CODE = "/forget_password_code";

  public static final String RESET_PASSWORD = "/reset_password";

  public static final String LOGIN_CONTINUE = "/continue";

  public static final String LOGIN_MFA_PATH = LOGIN_PATH + "/mfa";

  private AuthConstants() {}
}
