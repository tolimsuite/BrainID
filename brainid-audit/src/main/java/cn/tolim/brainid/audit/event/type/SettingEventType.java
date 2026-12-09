package cn.tolim.brainid.audit.event.type;

import static cn.tolim.brainid.audit.event.ConsoleResource.*;

import cn.tolim.brainid.audit.event.Type;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;

public class SettingEventType {

  public static Type SAVE_LOGIN_SECURITY_BASIC_SETTINGS =
      new Type(
          "brainid:event:setting:save_security_basic",
          "Save security basics",
          SECURITY_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_PASSWORD_POLICY =
      new Type(
          "brainid:event:setting:save_password_policy",
          "Save password policy",
          PASSWORD_POLICY_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type UPDATE_PASSWORD_POLICY =
      new Type(
          "brainid:event:setting:update_password_policy",
          "Update password policy",
          PASSWORD_POLICY_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_PASSWORD_POLICY =
      new Type(
          "brainid:event:setting:delete_password_policy",
          "Delete password policy",
          PASSWORD_POLICY_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ENABLE_PASSWORD_POLICY =
      new Type(
          "brainid:event:setting:enable_password_policy",
          "Enable password policy",
          PASSWORD_POLICY_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DISABLE_PASSWORD_POLICY =
      new Type(
          "brainid:event:setting:disable_password_policy",
          "Disable password policy",
          PASSWORD_POLICY_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SORT_PASSWORD_POLICY =
      new Type(
          "brainid:event:setting:sort_password_policy",
          "Update password policy priority",
          PASSWORD_POLICY_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_SECURITY_POLICY_SETTINGS =
      new Type(
          "brainid:event:setting:save_security_policy",
          "Save security defense policy",
          SECURITY_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ADD_ADMINISTRATOR_ROLE =
      new Type(
          "brainid:event:setting:add_administrator_role",
          "Add role",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_ADMINISTRATOR_ROLE =
      new Type(
          "brainid:event:setting:delete_administrator_role",
          "Delete role",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type UPDATE_ADMINISTRATOR_ROLE =
      new Type(
          "brainid:event:setting:update_administrator_role",
          "Update role",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ENABLE_ADMINISTRATOR_ROLE =
      new Type(
          "brainid:event:setting:enable_administrator_role",
          "Enable role",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DISABLE_ADMINISTRATOR_ROLE =
      new Type(
          "brainid:event:setting:disable_administrator_role",
          "Disable role",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ADD_ADMINISTRATOR =
      new Type(
          "brainid:event:setting:add_administrator",
          "Add administrator",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_ADMINISTRATOR =
      new Type(
          "brainid:event:setting:delete_administrator",
          "Delete administrator",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type UPDATE_ADMINISTRATOR =
      new Type(
          "brainid:event:setting:update_administrator",
          "Update administrator",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ENABLE_ADMINISTRATOR =
      new Type(
          "brainid:event:setting:enable_administrator",
          "Enable administrator",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DISABLE_ADMINISTRATOR =
      new Type(
          "brainid:event:setting:disable_administrator",
          "Disable administrator",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type RESET_ADMINISTRATOR_PASSWORD =
      new Type(
          "brainid:event:setting:reset_administrator_password",
          "Reset administrator password",
          ADMINISTRATOR_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_MAIL_TEMPLATE =
      new Type(
          "brainid:event:setting:save_mail_template",
          "Save mail template",
          MESSAGE_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type OFF_MAIL_SERVICE =
      new Type(
          "brainid:event:setting:off_mail_service",
          "Disable mail service",
          MESSAGE_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_MAIL_SERVICE =
      new Type(
          "brainid:event:setting:save_mail_service",
          "Save mail service",
          MESSAGE_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type OFF_SMS_SERVICE =
      new Type(
          "brainid:event:setting:off_sms_verify_service",
          "Disable SMS verification service",
          MESSAGE_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_SMS_SERVICE =
      new Type(
          "brainid:event:setting:save_sms_verify_service",
          "Save SMS verification service",
          MESSAGE_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type OFF_STORAGE_SERVICE =
      new Type(
          "brainid:event:setting:off_storage_service",
          "Disable storage service",
          STORAGE_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_STORAGE_SERVICE =
      new Type(
          "brainid:event:setting:save_storage_service",
          "Save storage service",
          STORAGE_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type OFF_GEO_LOCATION_SERVICE =
      new Type(
          "brainid:event:setting:off_geoip_service",
          "Disable geolocation service",
          GEO_LOCATION_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_GEO_LOCATION_SERVICE =
      new Type(
          "brainid:event:setting:save_geoip_service",
          "Save geolocation service",
          GEO_LOCATION_RESOURCE,
          List.of(UserType.ADMIN));
}
