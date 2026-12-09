package cn.tolim.brainid.mgt.pojo.result.account;

import cn.tolim.brainid.communal.enums.account.OrganizationType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Get organization")
public class OrganizationResult implements Serializable {
  @Serial private static final long serialVersionUID = -150631305460653395L;

  @Schema(description = "ID")
  private String id;

  @Schema(description = "Name")
  private String name;

  @Schema(description = "Display path")
  private String displayPath;

  @Schema(description = "Code")
  private String code;

  @Schema(description = "Order")
  private String order;

  @Schema(description = "Organization type")
  private OrganizationType type;

  @Schema(description = "Remark")
  private String remark;
}
