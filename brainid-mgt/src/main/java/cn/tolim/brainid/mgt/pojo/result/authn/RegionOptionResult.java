package cn.tolim.brainid.mgt.pojo.result.authn;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Selectable region")
public class RegionOptionResult {

  @Schema(description = "Region code")
  private String code;

  @Schema(description = "Region name")
  private String name;
}
