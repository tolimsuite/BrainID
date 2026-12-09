package cn.tolim.brainid.communal.entity.account.po;

import cn.tolim.brainid.communal.enums.account.OrganizationType;
import java.io.Serial;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Data
@Slf4j
@NoArgsConstructor
public class OrganizationPO implements Serializable {
  @Serial private static final long serialVersionUID = -150631305460653395L;

  private String id;

  private String name;

  private String code;

  private OrganizationType type;

  private String parentId;

  private String path;

  private String displayPath;

  private String externalId;

  private String dataOrigin;

  private String identitySourceId;

  private Long order;

  private Boolean leaf;

  private Boolean enabled;

  private String remark;

  private Boolean primary;

  private Map<String, Object> customFields;

  public OrganizationPO(
      String id,
      String name,
      String code,
      OrganizationType type,
      String parentId,
      String path,
      String displayPath,
      String externalId,
      String dataOrigin,
      String identitySourceId,
      Long order,
      Boolean leaf,
      Boolean enabled,
      String remark) {
    this.id = id;
    this.name = name;
    this.code = code;
    this.type = type;
    this.parentId = parentId;
    this.path = path;
    this.displayPath = displayPath;
    this.externalId = externalId;
    this.dataOrigin = dataOrigin;
    this.identitySourceId = identitySourceId;
    this.order = order;
    this.leaf = leaf;
    this.enabled = enabled;
    this.remark = remark;
  }
}
