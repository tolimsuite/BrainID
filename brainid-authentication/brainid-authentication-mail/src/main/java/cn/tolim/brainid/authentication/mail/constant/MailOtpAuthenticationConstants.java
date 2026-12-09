package cn.tolim.brainid.authentication.mail.constant;

import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGIN_PATH;

public final class MailOtpAuthenticationConstants {

  public static final String RECIPIENT_KEY = "recipient";
  public static final String CODE_KEY = "code";

  public static final String OTP_LOGIN = LOGIN_PATH + "/otp";
}
