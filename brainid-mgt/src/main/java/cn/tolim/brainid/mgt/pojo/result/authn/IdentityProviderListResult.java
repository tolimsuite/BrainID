package cn.tolim.brainid.mgt.pojo.result.authn;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Social identity provider list")
public class IdentityProviderListResult implements Serializable {

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Name")
  private String name;

  @Parameter(description = "Provider")
  private String type;

  @Parameter(description = "Enabled")
  private Boolean enabled;

  @Parameter(description = "Description")
  private String desc;

  @Parameter(description = "Remark")
  private String remark;
}
