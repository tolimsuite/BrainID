package cn.tolim.brainid.audit.event.type;

import static cn.tolim.brainid.audit.event.ConsoleResource.APP_GROUP_RESOURCE;
import static cn.tolim.brainid.audit.event.ConsoleResource.APP_RESOURCE;

import cn.tolim.brainid.audit.event.Type;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;

public class AppEventType {

  public static Type ADD_APP =
      new Type(
          "brainid:event:app:create", "Add application", APP_RESOURCE, List.of(UserType.ADMIN));

  public static Type ENABLE_APP =
      new Type(
          "brainid:event:app:enabled", "Enable application", APP_RESOURCE, List.of(UserType.ADMIN));

  public static Type DISABLE_APP =
      new Type(
          "brainid:event:app:disabled",
          "Disable application",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type UPDATE_APP =
      new Type(
          "brainid:event:app:update", "Update application", APP_RESOURCE, List.of(UserType.ADMIN));

  public static Type SAVE_APP_CONFIG =
      new Type(
          "brainid:event:app:save:config",
          "Save application configuration",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_APP =
      new Type(
          "brainid:event:app:delete", "Delete application", APP_RESOURCE, List.of(UserType.ADMIN));

  public static Type APP_ACCESS_POLICY =
      new Type(
          "brainid:event:app:access_policy",
          "Add application access authorization",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ENABLE_APP_ACCESS_POLICY =
      new Type(
          "brainid:event:app:enable_access_policy",
          "Enable application access authorization",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DISABLE_APP_ACCESS_POLICY =
      new Type(
          "brainid:event:app:disable_access_policy",
          "Disable application access authorization",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type APP_CANCEL_ACCESS_POLICY =
      new Type(
          "brainid:event:app:cancel_access_policy",
          "Revoke application access authorization",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ADD_APP_ACCOUNT =
      new Type(
          "brainid:event:app:add_app_account",
          "Add application account",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type UPDATE_DEFAULT_APP_ACCOUNT =
      new Type(
          "brainid:event:app:update_default_app_account",
          "Update default application account",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_APP_ACCOUNT =
      new Type(
          "brainid:event:app:delete_app_account",
          "Delete application account",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_SSO_CONFIG =
      new Type(
          "brainid:event:app:save_sso_config",
          "Save SSO configuration",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_APP_PERMISSION_RESOURCE =
      new Type(
          "brainid:event:app:save_app_permission_resource",
          "Save application permission resource",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type UPDATE_APP_PERMISSION_RESOURCE =
      new Type(
          "brainid:event:app:update_app_permission_resource",
          "Update application permission resource",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_APP_PERMISSION_RESOURCE =
      new Type(
          "brainid:event:app:delete_app_permission_resource",
          "Delete application permission resource",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ENABLE_APP_PERMISSION_RESOURCE =
      new Type(
          "brainid:event:app:enable_app_permission_resource",
          "Enable application permission resource",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DISABLE_APP_PERMISSION_RESOURCE =
      new Type(
          "brainid:event:app:disable_app_permission_resource",
          "Disable application permission resource",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_USER_IDP_BIND =
      new Type(
          "brainid:event:app:delete_user_idp_bind",
          "Remove user identity provider binding",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_APP_PERMISSION_ROLE =
      new Type(
          "brainid:event:app:save_app_permission_role",
          "Add application role",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type UPDATE_APP_PERMISSION_ROLE =
      new Type(
          "brainid:event:app:update_app_permission_role",
          "Update application role",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_APP_PERMISSION_ROLE =
      new Type(
          "brainid:event:app:delete_app_permission_role",
          "Delete application role",
          APP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ADD_APP_GROUP =
      new Type(
          "brainid:event:app_group:create",
          "Add application group",
          APP_GROUP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type UPDATE_APP_GROUP =
      new Type(
          "brainid:event:app_group:update",
          "Update application group",
          APP_GROUP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_APP_GROUP =
      new Type(
          "brainid:event:app_group:delete",
          "Delete application group",
          APP_GROUP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type REMOVE_APP_GROUP_ASSOCIATION =
      new Type(
          "brainid:event:remove_app_group_association",
          "Remove application group association",
          APP_GROUP_RESOURCE,
          List.of(UserType.ADMIN));
}
