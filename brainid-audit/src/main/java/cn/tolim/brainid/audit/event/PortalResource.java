package cn.tolim.brainid.audit.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
public class PortalResource extends Resource {

  private String code;

  private String name;

  @Override
  public String toString() {
    return String.format("[%s](%s)", name, code);
  }

  public static PortalResource MY_ACCOUNT_RESOURCE =
      new PortalResource("brainid:event:resource:my_account", "My account");

  public static PortalResource MY_APP_RESOURCE =
      new PortalResource("brainid:event:resource:my_app", "My applications");

  public static PortalResource SESSION_RESOURCE =
      new PortalResource("brainid:event:resource:session", "Session management");
}
