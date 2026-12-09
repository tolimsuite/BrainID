package cn.tolim.brainid.openapi.pojo.result;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Organization membership")
public class OrganizationMember implements Serializable {

  @Serial private static final long serialVersionUID = 5599721546299698344L;

  @Schema(description = "ID")
  private String id;

  @Schema(description = "User ID")
  private String userId;

  @Schema(description = "Organization ID")
  private String orgId;
}
