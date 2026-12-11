package cn.tolim.brainid.mgt.pojo.update.authn;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;

@Data
@Schema(description = "Identity provider update request")
public class IdpUpdateParam implements Serializable {
  @Serial private static final long serialVersionUID = -1440230086940289961L;

  @NotBlank(message = "{validation.mgt.id.required}")
  @Schema(description = "ID")
  private String id;

  @NotBlank(message = "{validation.mgt.name.required}")
  @Schema(description = "Name")
  private String name;

  @NotNull(message = "{validation.mgt.platform.required}")
  @Schema(description = "Platform")
  private String type;

  @NotNull(message = "{validation.mgt.configuration_json.required}")
  @Schema(description = "Configuration JSON")
  private Map<String, Object> config;

  @Schema(description = "Remark")
  private String remark;

  @Schema(description = "Displayed")
  private Boolean displayed;
}
