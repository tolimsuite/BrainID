package cn.tolim.brainid.support.util;

import java.util.regex.Pattern;

public final class EmailUtils {

  private static final Pattern EMAIL_PATTERN =
      Pattern.compile(
          "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$");

  private EmailUtils() {}

  public static boolean isEmailValidate(String email) {
    return email != null && EMAIL_PATTERN.matcher(email).matches();
  }
}
