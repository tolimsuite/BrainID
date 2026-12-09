package cn.tolim.brainid.audit.event.type;

import static cn.tolim.brainid.audit.event.PortalResource.MY_ACCOUNT_RESOURCE;
import static cn.tolim.brainid.audit.event.PortalResource.MY_APP_RESOURCE;

import cn.tolim.brainid.audit.event.ConsoleResource;
import cn.tolim.brainid.audit.event.Type;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;

public class PortalEventType {

  public static Type APP_SSO =
      new Type("brainid:event:app:sso", "Single sign-on", MY_APP_RESOURCE, List.of(UserType.USER));

  public static Type APP_SLO =
      new Type(
          "brainid:event:app:login", "Single sign-out", MY_APP_RESOURCE, List.of(UserType.USER));

  public static Type BIND_IDP_USER =
      new Type(
          "brainid:event:account:bind_idp_user",
          "Bind identity provider",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type UNBIND_IDP_USER =
      new Type(
          "brainid:event:account:unbind_idp_user",
          "Unbind identity provider",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type MODIFY_ACCOUNT_INFO =
      new Type(
          "brainid:event:account:update_account_info",
          "Update account",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type MODIFY_USER_EMAIL =
      new Type(
          "brainid:event:account:update_email",
          "Change email",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type MODIFY_USER_PHONE =
      new Type(
          "brainid:event:account:update_phone",
          "Change phone",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type MODIFY_USER_PASSWORD =
      new Type(
          "brainid:event:account:update_password",
          "Change password",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type BIND_MFA =
      new Type(
          "brainid:event:account:bind_maf",
          "Bind MFA",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type PREPARE_MODIFY_PASSWORD =
      new Type(
          "brainid:event:account:prepare_modify_password",
          "Prepare password change",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type PREPARE_MODIFY_PHONE =
      new Type(
          "brainid:event:account:prepare_modify_phone",
          "Prepare phone change",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type PREPARE_MODIFY_EMAIL =
      new Type(
          "brainid:event:account:prepare_modify_email",
          "Prepare email change",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type PREPARE_BIND_MFA =
      new Type(
          "brainid:event:account:prepare_bind_mfa",
          "Prepare MFA binding",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type UNBIND_MFA =
      new Type(
          "brainid:event:account:unbind_maf",
          "Unbind MFA",
          MY_ACCOUNT_RESOURCE,
          List.of(UserType.USER));

  public static Type LOGIN_PORTAL =
      new Type(
          "brainid:event:login:portal",
          "Sign in to portal",
          ConsoleResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.USER));

  public static Type LOGOUT_PORTAL =
      new Type(
          "brainid:event:logout:portal",
          "Sign out of portal",
          ConsoleResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.USER));
}
