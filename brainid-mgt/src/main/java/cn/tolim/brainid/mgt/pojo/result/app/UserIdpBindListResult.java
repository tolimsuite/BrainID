package cn.tolim.brainid.mgt.pojo.result.app;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Schema(description = "User identity provider binding list response")
public class UserIdpBindListResult {

  @Schema(description = "id")
  private String id;

  @Schema(description = "open id")
  private String openId;

  @Schema(description = "Provider name")
  private String idpName;

  @Schema(description = "Provider category")
  private String idpType;

  @Schema(description = "Bind time")
  private LocalDateTime bindTime;
}
