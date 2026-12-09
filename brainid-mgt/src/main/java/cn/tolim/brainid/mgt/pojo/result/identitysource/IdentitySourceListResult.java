package cn.tolim.brainid.mgt.pojo.result.identitysource;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Identity source list")
public class IdentitySourceListResult implements Serializable {

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Name")
  private String name;

  @Parameter(description = "Icon")
  private String icon;

  @Parameter(description = "Description")
  private String desc;

  @Parameter(description = "Provider")
  private String provider;

  @Parameter(description = "Remark")
  private String remark;

  @Parameter(description = "Enabled")
  private Boolean enabled;
}
