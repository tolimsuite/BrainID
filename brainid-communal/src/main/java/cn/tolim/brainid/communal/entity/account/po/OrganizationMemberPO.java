package cn.tolim.brainid.communal.entity.account.po;

import java.io.Serial;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrganizationMemberPO implements Serializable {
  @Serial private static final long serialVersionUID = -150631305460653395L;

  private String id;

  private String userId;

  private String orgId;

  private String orgName;

  private String displayPath;

  public OrganizationMemberPO(
      String id, String userId, String orgId, String orgName, String displayPath) {
    this.id = String.valueOf(id);
    this.userId = String.valueOf(userId);
    this.orgId = orgId;
    this.orgName = orgName;
    this.displayPath = displayPath;
  }
}
