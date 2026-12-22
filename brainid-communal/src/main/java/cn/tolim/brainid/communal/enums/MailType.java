package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.communal.message.mail.MailTemplateResources;
import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum MailType implements BaseEnum {
  BIND_EMAIL("bind_email", "bind-mail-content"),

  UPDATE_BIND_MAIL("update_bind_mail", "update-bind-mail-content"),

  FORGET_PASSWORD("forget_password", "update-password-content"),

  UPDATE_PASSWORD("update_password", "update-password-content"),

  RESET_PASSWORD("reset_password", "reset-password-content"),

  RESET_PASSWORD_CONFIRM("reset_password_confirm", "reset-password-confirm-content"),

  LOGIN("login", "login-content"),

  MFA("mfa", "mfa-content"),

  PASSWORD_SOON_EXPIRED_REMIND(
      "password_soon_expired_remind", "password-soon-expired-content"),

  WELCOME_MAIL("welcome_mail", "welcome-mail-content");

  @JsonValue private final String code;

  private final String content;

  MailType(String code, String content) {
    this.code = code;
    this.content = content;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.mail_type." + code + ".desc");
  }

  public String getName() {
    return Messages.get("display.mail_type." + code + ".name");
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
