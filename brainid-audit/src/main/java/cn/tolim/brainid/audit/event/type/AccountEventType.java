package cn.tolim.brainid.audit.event.type;

import static cn.tolim.brainid.audit.event.MgtResource.*;
import static cn.tolim.brainid.support.security.userdetails.UserType.ADMIN;

import cn.tolim.brainid.audit.event.Type;
import java.util.List;

public class AccountEventType {

  public static Type CREATE_USER =
      new Type(
          "brainid:event:account:create_user", "Create user", ORG_ACCOUNT_RESOURCE, List.of(ADMIN));

  public static Type UPDATE_USER =
      new Type(
          "brainid:event:account:update_user", "Update user", ORG_ACCOUNT_RESOURCE, List.of(ADMIN));

  public static Type DELETE_USER =
      new Type(
          "brainid:event:account:delete_user", "Delete user", ORG_ACCOUNT_RESOURCE, List.of(ADMIN));

  public static Type MERGE_USER =
      new Type(
          "brainid:event:account:merge_user", "Merge user", ORG_ACCOUNT_RESOURCE, List.of(ADMIN));

  public static Type DISABLE_USER =
      new Type(
          "brainid:event:account:disabled_user",
          "Disable user",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type ENABLE_USER =
      new Type(
          "brainid:event:account:enabled_user",
          "Enable user",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type CREATE_ORG =
      new Type(
          "brainid:event:account:create_organization",
          "Create organization",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type UPDATE_ORG =
      new Type(
          "brainid:event:account:update_organization",
          "Update organization",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type DELETE_ORGANIZATION =
      new Type(
          "brainid:event:account:delete_organization",
          "Delete organization",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type MOVE_ORGANIZATION =
      new Type(
          "brainid:event:account:move_organization",
          "Move organization",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type CREATE_ORGANIZATION_MEMBER =
      new Type(
          "brainid:event:account:create_organization_member",
          "Add organization user",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type USER_RESIGN =
      new Type(
          "brainid:event:account:user_resign",
          "Offboard user",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type MODIFY_USER_EMAIL =
      new Type(
          "brainid:event:account:update_email",
          "Change email",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type MODIFY_USER_PHONE =
      new Type(
          "brainid:event:account:update_phone",
          "Change phone",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type MODIFY_USER_PASSWORD =
      new Type(
          "brainid:event:account:update_password",
          "Change password",
          ORG_ACCOUNT_RESOURCE,
          List.of(ADMIN));

  public static Type UNLOCK_USER =
      new Type(
          "brainid:event:account:unlock_user", "Unlock user", ORG_ACCOUNT_RESOURCE, List.of(ADMIN));

  public static Type CREATE_USER_GROUP =
      new Type(
          "brainid:event:account:create_user_group",
          "Create static user group",
          USER_GROUP_RESOURCE,
          List.of(ADMIN));

  public static Type UPDATE_USER_GROUP =
      new Type(
          "brainid:event:account:update_user_group",
          "Update static user group",
          USER_GROUP_RESOURCE,
          List.of(ADMIN));

  public static Type DELETE_USER_GROUP =
      new Type(
          "brainid:event:account:delete_user_group",
          "Delete static user group",
          USER_GROUP_RESOURCE,
          List.of(ADMIN));

  public static Type ADD_USER_GROUP_MEMBER =
      new Type(
          "brainid:event:account:add_user_group_member",
          "Add static user group member",
          USER_GROUP_RESOURCE,
          List.of(ADMIN));

  public static Type REMOVE_USER_GROUP_MEMBER =
      new Type(
          "brainid:event:account:remove_user_group_member",
          "Remove static user group member",
          USER_GROUP_RESOURCE,
          List.of(ADMIN));

  public static Type CREATE_USER_DYNAMIC_GROUP =
      new Type(
          "brainid:event:account:create_user_dynamic_group",
          "Create dynamic user group",
          USER_GROUP_RESOURCE,
          List.of(ADMIN));

  public static Type UPDATE_USER_DYNAMIC_GROUP =
      new Type(
          "brainid:event:account:update_user_dynamic_group",
          "Update dynamic user group",
          USER_GROUP_RESOURCE,
          List.of(ADMIN));

  public static Type UPDATE_USER_DYNAMIC_GROUP_FILTER_RULE =
      new Type(
          "brainid:event:account:update_user_dynamic_group:filter_rule",
          "Edit dynamic user group filter rule",
          USER_GROUP_RESOURCE,
          List.of(ADMIN));

  public static Type DELETE_USER_DYNAMIC_GROUP =
      new Type(
          "brainid:event:account:delete_user_dynamic_group",
          "Delete dynamic user group",
          USER_GROUP_RESOURCE,
          List.of(ADMIN));

  public static Type CREATE_IDENTITY_RESOURCE =
      new Type(
          "brainid:event:account:create_identity_resource",
          "Create identity source",
          IDENTITY_SOURCE_RESOURCE,
          List.of(ADMIN));

  public static Type UPDATE_IDENTITY_RESOURCE =
      new Type(
          "brainid:event:account:update_identity_resource",
          "Update identity source",
          IDENTITY_SOURCE_RESOURCE,
          List.of(ADMIN));

  public static Type DELETE_IDENTITY_RESOURCE =
      new Type(
          "brainid:event:account:delete_identity_resource",
          "Delete identity source",
          IDENTITY_SOURCE_RESOURCE,
          List.of(ADMIN));

  public static Type ENABLE_IDENTITY_RESOURCE =
      new Type(
          "brainid:event:account:enable_identity_resource",
          "Enable identity source",
          IDENTITY_SOURCE_RESOURCE,
          List.of(ADMIN));

  public static Type DISABLE_IDENTITY_RESOURCE =
      new Type(
          "brainid:event:account:disable_identity_resource",
          "Disable identity source",
          IDENTITY_SOURCE_RESOURCE,
          List.of(ADMIN));

  public static Type IDENTITY_RESOURCE_SYNC =
      new Type(
          "brainid:event:account:identity_resource_sync",
          "Identity source synchronization",
          IDENTITY_SOURCE_RESOURCE,
          List.of(ADMIN));
}
