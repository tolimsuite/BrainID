package cn.tolim.brainid.mgt.pojo.save.authn;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;

@Data
@Schema(description = "Identity provider save request")
public class IdentityProviderCreateParam implements Serializable {
  @Serial private static final long serialVersionUID = -1440230086940289961L;

  @NotBlank(message = "Identity provider name must not be empty")
  @Schema(description = "Identity provider name")
  private String name;

  @NotNull(message = "Provider must not be empty")
  @Schema(description = "Provider")
  private String type;

  @NotNull(message = "Identity source type must not be empty")
  @Schema(description = "Identity source type")
  private String category;

  @NotNull(message = "Configuration must not be empty")
  @Schema(description = "Configuration JSON")
  private Map<String, Object> config;

  @Schema(description = "Displayed")
  private Boolean displayed;

  @Schema(description = "Remark")
  private String remark;
}
