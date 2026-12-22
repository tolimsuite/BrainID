package cn.tolim.brainid.mgt.pojo.query.authn;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "Authentication policy list query")
@ParameterObject
public class AuthenticationPolicyListQuery {

  @Schema(description = "Policy name")
  private String name;

  @Schema(description = "Enabled state")
  private Boolean enabled;
}
