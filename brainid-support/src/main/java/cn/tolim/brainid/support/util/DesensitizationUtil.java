package cn.tolim.brainid.support.util;

public class DesensitizationUtil {

  public static String left(String fullName, int index) {
    if (org.apache.commons.lang3.StringUtils.isBlank(fullName)) {
      return "";
    }
    String name = org.apache.commons.lang3.StringUtils.left(fullName, index);
    return org.apache.commons.lang3.StringUtils.rightPad(
        name, org.apache.commons.lang3.StringUtils.length(fullName), "*");
  }

  public static String around(String name, int index, int end) {
    if (org.apache.commons.lang3.StringUtils.isBlank(name)) {
      return "";
    }
    return org.apache.commons.lang3.StringUtils.left(name, index)
        .concat(
            org.apache.commons.lang3.StringUtils.removeStart(
                org.apache.commons.lang3.StringUtils.leftPad(
                    org.apache.commons.lang3.StringUtils.right(name, end),
                    org.apache.commons.lang3.StringUtils.length(name),
                    "*"),
                "***"));
  }

  public static String right(String num, int end) {
    if (org.apache.commons.lang3.StringUtils.isBlank(num)) {
      return "";
    }
    return org.apache.commons.lang3.StringUtils.leftPad(
        org.apache.commons.lang3.StringUtils.right(num, end),
        org.apache.commons.lang3.StringUtils.length(num),
        "*");
  }

  public static String phoneEncrypt(String mobile) {
    if (org.apache.commons.lang3.StringUtils.isEmpty(mobile) || (mobile.length() != 11)) {
      return mobile;
    }
    return mobile.replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2");
  }

  public static String emailEncrypt(String email) {
    if (org.apache.commons.lang3.StringUtils.isBlank(email)) {
      return "";
    }
    return email.replaceAll("(^\\w)[^@]*(@.*$)", "$1****$2");
  }

  public static String idEncrypt(String id) {
    if (org.apache.commons.lang3.StringUtils.isEmpty(id) || (id.length() < 8)) {
      return id;
    }
    return id.replaceAll("(?<=\\w{3})\\w(?=\\w{4})", "*");
  }

  public static String idPassport(String id) {
    if (org.apache.commons.lang3.StringUtils.isEmpty(id) || (id.length() < 8)) {
      return id;
    }
    return id.substring(0, 2)
        + new String(new char[id.length() - 5]).replace("\0", "*")
        + id.substring(id.length() - 3);
  }

  public static String idPassport(String id, int sensitiveSize) {
    if (org.apache.commons.lang3.StringUtils.isBlank(id)) {
      return "";
    }
    int length = org.apache.commons.lang3.StringUtils.length(id);
    return org.apache.commons.lang3.StringUtils.rightPad(
        org.apache.commons.lang3.StringUtils.left(id, length - sensitiveSize), length, "*");
  }
}
