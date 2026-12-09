package cn.tolim.brainid.audit.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
public class ConsoleResource extends Resource {

  private String code;

  private String name;

  @Override
  public String toString() {
    return String.format("[%s](%s)", name, code);
  }

  public static ConsoleResource ORG_ACCOUNT_RESOURCE =
      new ConsoleResource("brainid:event:resource:org_account", "Organization and users");

  public static ConsoleResource USER_GROUP_RESOURCE =
      new ConsoleResource("brainid:event:resource:user_group", "User group management");

  public static ConsoleResource IDENTITY_SOURCE_RESOURCE =
      new ConsoleResource("brainid:event:resource:identity_source", "Identity source management");

  public static ConsoleResource AUTHENTICATION_RESOURCE =
      new ConsoleResource("brainid:event:resource:authentication", "Authentication management");

  public static ConsoleResource IDP_RESOURCE =
      new ConsoleResource("brainid:event:resource:idp", "Identity provider");

  public static ConsoleResource APP_RESOURCE =
      new ConsoleResource("brainid:event:resource:application", "Application management");

  public static ConsoleResource SECURITY_RESOURCE =
      new ConsoleResource("brainid:event:resource:security", "General security");

  public static ConsoleResource PASSWORD_POLICY_RESOURCE =
      new ConsoleResource("brainid:event:resource:password_policy", "Password policy");

  public static ConsoleResource ADMINISTRATOR_RESOURCE =
      new ConsoleResource("brainid:event:resource:administrator", "System administrator");

  public static ConsoleResource MESSAGE_RESOURCE =
      new ConsoleResource("brainid:event:resource:message", "Message settings");

  public static ConsoleResource GEO_LOCATION_RESOURCE =
      new ConsoleResource("brainid:event:resource:geo_location", "IP geolocation database");

  public static ConsoleResource STORAGE_RESOURCE =
      new ConsoleResource("brainid:event:resource:storage", "Storage configuration");

  public static ConsoleResource SESSION_RESOURCE =
      new ConsoleResource("brainid:event:resource:session", "Session management");

  public static ConsoleResource APP_GROUP_RESOURCE =
      new ConsoleResource("brainid:event:resource:app_group", "Application group management");
}
