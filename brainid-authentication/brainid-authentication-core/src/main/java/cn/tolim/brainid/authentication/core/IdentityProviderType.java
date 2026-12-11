package cn.tolim.brainid.authentication.core;

import static cn.tolim.brainid.communal.constant.AuthnConstants.AUTHN_PATH;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGIN_PATH;

import cn.tolim.brainid.support.i18n.Messages;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.util.Assert;

public final class IdentityProviderType {

  public static final IdentityProviderType FEISHU_OAUTH =
      new IdentityProviderType("feishu_oauth", "Feishu authentication", "Authenticate with Feishu");

  public static final IdentityProviderType DINGTALK_OAUTH =
      new IdentityProviderType(
          "dingtalk_oauth", "DingTalk authentication", "Authenticate with DingTalk");

  public static final IdentityProviderType SMS =
      new IdentityProviderType("sms", "SMS code", "Authenticate with an SMS verification code");

  public static final IdentityProviderType MAIL =
      new IdentityProviderType(
          "mail", "Email code", "Authenticate with an email verification code");

  public static final IdentityProviderType USERNAME_PASSWORD =
      new IdentityProviderType(
          "username_password", "Account password", "Authenticate with username and password");

  public static final IdentityProviderType FORM =
      new IdentityProviderType("form", "Form", "Authenticate with a form submission");

  public static final IdentityProviderType JWT =
      new IdentityProviderType("jwt", "JWT", "Authenticate with a JWT");

  private final String value;
  private final String name;
  private final String desc;

  public IdentityProviderType(String value, String name, String desc) {
    Assert.hasText(value, "value cannot be empty");
    this.value = value;
    this.name = name;
    this.desc = desc;
  }

  public String value() {
    return this.value;
  }

  public static IdentityProviderType getIdentityProviderType(String type) {
    if (FEISHU_OAUTH.value().equals(type)) {
      return FEISHU_OAUTH;
    }
    if (DINGTALK_OAUTH.value().equals(type)) {
      return DINGTALK_OAUTH;
    }
    if (MAIL.value().equals(type)) {
      return MAIL;
    }
    if (SMS.value().equals(type)) {
      return SMS;
    }
    if (USERNAME_PASSWORD.value().equals(type)) {
      return USERNAME_PASSWORD;
    }
    if (FORM.value().equals(type)) {
      return FORM;
    }
    if (JWT.value().equals(type)) {
      return JWT;
    }
    throw new IllegalArgumentException(Messages.get("error.authentication.idp.unknown_type"));
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) {
      return true;
    }
    if (obj == null || this.getClass() != obj.getClass()) {
      return false;
    }
    IdentityProviderType that = (IdentityProviderType) obj;
    return this.value().equals(that.value());
  }

  @Override
  public int hashCode() {
    return this.value().hashCode();
  }

  public String name() {
    return name;
  }

  public String desc() {
    return desc;
  }

  @JsonIgnore
  public String getLoginPathPrefix() {
    return LOGIN_PATH + "/" + value();
  }

  @JsonIgnore
  public String getAuthorizationPathPrefix() {
    return AUTHN_PATH + "/" + value();
  }

  public static int size() {
    return 4;
  }

  @Override
  public String toString() {
    return "IdentityProviderType["
        + "value="
        + value
        + ", "
        + "name="
        + name
        + ", "
        + "desc="
        + desc
        + ']';
  }
}
