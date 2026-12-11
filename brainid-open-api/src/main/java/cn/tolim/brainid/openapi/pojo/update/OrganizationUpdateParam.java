package cn.tolim.brainid.openapi.pojo.update;

import cn.tolim.brainid.communal.enums.account.OrganizationType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Update organization request")
public class OrganizationUpdateParam implements Serializable {
  @Serial private static final long serialVersionUID = 4570955457331971748L;

  @Schema(description = "Organization ID")
  @NotBlank(message = "{validation.open_api.org_update.id.required}")
  private String id;

  @Schema(description = "Organization name")
  @NotBlank(message = "{validation.open_api.org_update.name.required}")
  private String name;

  @Schema(description = "Organization type")
  @NotNull(message = "{validation.open_api.organization_type.required}")
  private OrganizationType type;

  @Schema(description = "Organization description")
  private String desc;

  @Schema(description = "Organization order")
  private String order;

  @Schema(description = "Enabled")
  private Boolean enabled;
}
