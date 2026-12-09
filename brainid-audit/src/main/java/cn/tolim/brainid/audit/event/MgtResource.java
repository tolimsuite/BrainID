package cn.tolim.brainid.audit.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
public class MgtResource extends Resource {

  private String code;

  private String name;

  @Override
  public String toString() {
    return String.format("[%s](%s)", name, code);
  }

  public static MgtResource ORG_ACCOUNT_RESOURCE =
      new MgtResource("brainid:event:resource:org_account", "Organization and users");

  public static MgtResource USER_GROUP_RESOURCE =
      new MgtResource("brainid:event:resource:user_group", "User group management");

  public static MgtResource IDENTITY_SOURCE_RESOURCE =
      new MgtResource("brainid:event:resource:identity_source", "Identity source management");

  public static MgtResource AUTHENTICATION_RESOURCE =
      new MgtResource("brainid:event:resource:authentication", "Authentication management");

  public static MgtResource IDP_RESOURCE =
      new MgtResource("brainid:event:resource:idp", "Identity provider");

  public static MgtResource APP_RESOURCE =
      new MgtResource("brainid:event:resource:application", "Application management");

  public static MgtResource SECURITY_RESOURCE =
      new MgtResource("brainid:event:resource:security", "General security");

  public static MgtResource PASSWORD_POLICY_RESOURCE =
      new MgtResource("brainid:event:resource:password_policy", "Password policy");

  public static MgtResource ADMINISTRATOR_RESOURCE =
      new MgtResource("brainid:event:resource:administrator", "System administrator");

  public static MgtResource MESSAGE_RESOURCE =
      new MgtResource("brainid:event:resource:message", "Message settings");

  public static MgtResource GEO_LOCATION_RESOURCE =
      new MgtResource("brainid:event:resource:geo_location", "IP geolocation database");

  public static MgtResource STORAGE_RESOURCE =
      new MgtResource("brainid:event:resource:storage", "Storage configuration");

  public static MgtResource SESSION_RESOURCE =
      new MgtResource("brainid:event:resource:session", "Session management");

  public static MgtResource APP_GROUP_RESOURCE =
      new MgtResource("brainid:event:resource:app_group", "Application group management");
}
