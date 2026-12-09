package cn.tolim.brainid.mgt.pojo.result.setting;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Security basic settings response")
public class SecurityBasicConfigResult implements Serializable {

  @Parameter(description = "Session validity seconds")
  private Integer sessionValidTime;

  @Parameter(description = "Verification code validity seconds")
  private Integer verifyCodeValidTime;

  @Schema(description = "Remember-me validity seconds")
  private Integer rememberMeValidTime;

  @Parameter(description = "Maximum concurrent sessions")
  private Integer sessionMaximum;
}
