package cn.tolim.brainid.mgt.pojo.result.analysis;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Overview summary response")
public class OverviewResult implements Serializable {

  @Schema(description = "Today authentication count")
  private String todayAuthnCount;

  @Schema(description = "Identity provider count")
  private String idpCount;

  @Schema(description = "User count")
  private String userCount;

  @Schema(description = "App count")
  private String appCount;
}
