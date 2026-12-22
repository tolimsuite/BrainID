package cn.tolim.brainid.audit.event.type;

import static cn.tolim.brainid.audit.event.MgtResource.IDP_RESOURCE;

import cn.tolim.brainid.audit.event.MgtResource;
import cn.tolim.brainid.audit.event.Type;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;

public class AuthenticationEventType {

  public static Type ADD_IDP =
      new Type(
          "brainid:event:idp_add", "Add identity provider", IDP_RESOURCE, List.of(UserType.ADMIN));

  public static Type UPDATE_IDP =
      new Type(
          "brainid:event:idp_update",
          "Update identity provider",
          IDP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ENABLE_IDP =
      new Type(
          "brainid:event:idp_enabled",
          "Enable identity provider",
          IDP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DISABLE_IDP =
      new Type(
          "brainid:event:idp_disabled",
          "Disable identity provider",
          IDP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_IDP =
      new Type(
          "brainid:event:idp_delete",
          "Delete identity provider",
          IDP_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type LOGIN_MGT =
      new Type(
          "brainid:event:login:mgt",
          "Sign in to MGT",
          MgtResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type LOGOUT_MGT =
      new Type(
          "brainid:event:logout:mgt",
          "Sign out of MGT",
          MgtResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type SAVE_MFA_CONFIGURATION =
      new Type(
          "brainid:event:save_mfa_configuration",
          "Save MFA configuration",
          MgtResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type CREATE_AUTHENTICATION_POLICY =
      new Type(
          "brainid:event:create_authentication_policy",
          "Create authentication policy",
          MgtResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type UPDATE_AUTHENTICATION_POLICY =
      new Type(
          "brainid:event:update_authentication_policy",
          "Update authentication policy",
          MgtResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DELETE_AUTHENTICATION_POLICY =
      new Type(
          "brainid:event:delete_authentication_policy",
          "Delete authentication policy",
          MgtResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type ENABLE_AUTHENTICATION_POLICY =
      new Type(
          "brainid:event:enable_authentication_policy",
          "Enable authentication policy",
          MgtResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type DISABLE_AUTHENTICATION_POLICY =
      new Type(
          "brainid:event:disable_authentication_policy",
          "Disable authentication policy",
          MgtResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.ADMIN));
}
