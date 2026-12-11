package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.communal.message.mail.MailTemplateResources;
import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum MailType implements BaseEnum {
  BIND_EMAIL(
      "bind_email", "Bind email", "Sent when a user binds an email address.", "bind-mail-content"),

  UPDATE_BIND_MAIL(
      "update_bind_mail",
      "Update bound email",
      "Sent when a user changes the bound email address and requests a verification code.",
      "update-bind-mail-content"),

  FORGET_PASSWORD(
      "forget_password",
      "Forgot password",
      "Sent when a user forgets the password.",
      "update-password-content"),

  UPDATE_PASSWORD(
      "update_password",
      "Change password",
      "Sent when a user requests a password change.",
      "update-password-content"),

  RESET_PASSWORD(
      "reset_password",
      "Reset password",
      "Sent when a user requests a password change.",
      "reset-password-content"),

  RESET_PASSWORD_CONFIRM(
      "reset_password_confirm",
      "Password reset",
      "Sent when a user resets the password successfully.",
      "reset-password-confirm-content"),

  LOGIN(
      "login",
      "Login verification",
      "Sent when a user signs in with an email verification code.",
      "login-content"),

  PASSWORD_SOON_EXPIRED_REMIND(
      "password_soon_expired_remind",
      "Password expiring soon",
      "Sent when the password is about to expire.",
      "password-soon-expired-content"),

  WELCOME_MAIL(
      "welcome_mail",
      "Welcome email",
      "Sent when a user verifies the email address, or on first registration or sign-in when email"
          + " verification is disabled.",
      "welcome-mail-content");

  @JsonValue private final String code;

  private final String name;

  private final String desc;

  private final String content;

  MailType(String code, String name, String desc, String content) {
    this.code = code;
    this.name = name;
    this.desc = desc;
    this.content = content;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return desc;
  }

  public String getName() {
    return name;
  }

  public String getContent(Language language) {
    String locale = (language == null ? Language.EN : language).getLocale();
    return getMailContentPath() + content + "_" + locale + ".html";
  }

  public String getSubject(Language language) {
    return MailTemplateResources.getString(code + ".subject", language);
  }

  public String getSender(Language language) {
    return MailTemplateResources.getString(code + ".sender", language);
  }

  static String getMailContentPath() {
    return "mail/content/";
  }

  @EnumConvert
  public static MailType getType(String code) {
    MailType[] values = values();
    for (MailType status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    throw new NullPointerException(Messages.get("error.communal.enum.type_not_found"));
  }

  @Override
  public String toString() {
    return this.code;
  }
}
