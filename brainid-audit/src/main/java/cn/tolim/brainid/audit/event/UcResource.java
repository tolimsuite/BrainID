package cn.tolim.brainid.audit.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
public class UcResource extends Resource {

  private String code;

  private String name;

  @Override
  public String toString() {
    return String.format("[%s](%s)", name, code);
  }

  public static UcResource MY_ACCOUNT_RESOURCE =
      new UcResource("brainid:event:resource:my_account", "My account");

  public static UcResource MY_APP_RESOURCE =
      new UcResource("brainid:event:resource:my_app", "My applications");

  public static UcResource SESSION_RESOURCE =
      new UcResource("brainid:event:resource:session", "Session management");
}
