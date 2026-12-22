package cn.tolim.brainid.mgt.pojo.save.authn;

import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "MFA configuration save parameters")
public class MfaConfigurationSaveParam {

  @Valid
  @NotNull(message = "{validation.mgt.mfa_config.enabled_methods.required}")
  @Schema(description = "Enabled MFA methods")
  private List<@NotNull(message = "{validation.mgt.mfa_config.method.required}") MfaMethod>
      enabledMethods;
}
