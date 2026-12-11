package cn.tolim.brainid.mgt.pojo.save.setting;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Security policy create request")
public class SecurityDefensePolicyParam implements Serializable {

  @Parameter(description = "Login failure duration")
  private Integer loginFailureDuration;

  @Parameter(description = "Login failure count")
  private Integer loginFailureCount;

  @Parameter(description = "Auto-unlock time in minutes")
  private Integer autoUnlockTime;

  @Parameter(description = "Content security policy")
  @NotBlank(message = "{validation.mgt.content_security_policy.required}")
  private String contentSecurityPolicy;
}
