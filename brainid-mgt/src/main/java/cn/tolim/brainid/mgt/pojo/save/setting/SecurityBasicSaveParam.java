package cn.tolim.brainid.mgt.pojo.save.setting;

import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME_MAX;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME_MIN;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Security basic settings save request")
public class SecurityBasicSaveParam implements Serializable {

  @Parameter(description = "Session validity seconds")
  @Min(value = SECURITY_BASIC_SESSION_VALID_TIME_MIN, message = "{validation.mgt.session_valid_time.range}")
  @Max(value = SECURITY_BASIC_SESSION_VALID_TIME_MAX, message = "{validation.mgt.session_valid_time.range}")
  private Integer sessionValidTime;

  @Parameter(description = "Verification code validity seconds")
  private Integer verifyCodeValidTime;

  @Schema(description = "Remember-me validity seconds")
  private Integer rememberMeValidTime;

  @Parameter(description = "Maximum concurrent sessions")
  private Integer sessionMaximum;
}
