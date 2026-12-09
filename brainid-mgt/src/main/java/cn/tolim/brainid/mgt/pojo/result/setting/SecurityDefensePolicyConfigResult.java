package cn.tolim.brainid.mgt.pojo.result.setting;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Schema(description = "Get security policy")
@Data
public class SecurityDefensePolicyConfigResult implements Serializable {

  @Serial private static final long serialVersionUID = 2578080414501381617L;

  @Parameter(description = "Login failure duration")
  private Integer loginFailureDuration;

  @Parameter(description = "Login failure count")
  private Integer loginFailureCount;

  @Parameter(description = "Auto-unlock time in minutes")
  private Integer autoUnlockTime;

  @Parameter(description = "Content security policy")
  private String contentSecurityPolicy;
}
