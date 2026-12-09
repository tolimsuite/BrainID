package cn.tolim.brainid.audit.event.type;

import static cn.tolim.brainid.audit.event.ConsoleResource.IDP_RESOURCE;

import cn.tolim.brainid.audit.event.ConsoleResource;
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

  public static Type LOGIN_CONSOLE =
      new Type(
          "brainid:event:login:console",
          "Sign in to console",
          ConsoleResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.ADMIN));

  public static Type LOGOUT_CONSOLE =
      new Type(
          "brainid:event:logout:console",
          "Sign out of console",
          ConsoleResource.AUTHENTICATION_RESOURCE,
          List.of(UserType.ADMIN));
}
