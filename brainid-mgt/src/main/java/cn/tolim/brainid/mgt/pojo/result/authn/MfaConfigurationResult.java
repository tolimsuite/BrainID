package cn.tolim.brainid.mgt.pojo.result.authn;

import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "MFA configuration")
public class MfaConfigurationResult {

  @Schema(description = "Enabled MFA methods")
  private List<MfaMethod> enabledMethods;

  @Schema(description = "Supported MFA methods")
  private List<MfaMethod> supportedMethods;
}
