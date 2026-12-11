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

  @NotBlank(message = "{validation.mgt.identity_provider_name.required}")
  @Schema(description = "Identity provider name")
  private String name;

  @NotNull(message = "{validation.mgt.provider.required}")
  @Schema(description = "Provider")
  private String type;

  @NotNull(message = "{validation.mgt.identity_source_type.required}")
  @Schema(description = "Identity source type")
  private String category;

  @NotNull(message = "{validation.mgt.configuration.required}")
  @Schema(description = "Configuration JSON")
  private Map<String, Object> config;

  @Schema(description = "Displayed")
  private Boolean displayed;

  @Schema(description = "Remark")
  private String remark;
}
