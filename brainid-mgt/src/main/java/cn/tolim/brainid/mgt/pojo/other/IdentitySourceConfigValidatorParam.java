package cn.tolim.brainid.mgt.pojo.other;

import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;

@Data
@Schema(description = "Identity source configuration validator request")
public class IdentitySourceConfigValidatorParam implements Serializable {

  @Serial private static final long serialVersionUID = -360733000329499789L;

  @NotNull(message = "Identity source provider must not be empty")
  @Schema(description = "Identity source provider")
  private IdentitySourceProvider provider;

  @NotNull(message = "Validation configuration must not be empty")
  @Schema(description = "Configuration")
  private Map<String, Object> config;
}
