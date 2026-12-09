package cn.tolim.brainid.openapi.pojo.save;

import cn.tolim.brainid.communal.enums.account.OrganizationType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Create organization request")
public class OrganizationCreateParam implements Serializable {
  @Serial private static final long serialVersionUID = 3118058164024117164L;

  @Schema(description = "Code")
  private String code;

  @NotEmpty(message = "Select a parent organization")
  @Schema(description = "Parent organization")
  private String parentId;

  @Schema(description = "Organization name")
  @NotBlank(message = "Name must not be blank")
  private String name;

  @Schema(description = "Organization type")
  @NotNull(message = "Organization type must not be null")
  private OrganizationType type;

  @Schema(description = "External ID")
  private String externalId;

  @Schema(description = "Region")
  private String area;

  @Schema(description = "Organization description")
  private String desc;

  @Schema(description = "Organization order")
  private String order;

  @Schema(description = "Enabled")
  private Boolean enabled;
}
