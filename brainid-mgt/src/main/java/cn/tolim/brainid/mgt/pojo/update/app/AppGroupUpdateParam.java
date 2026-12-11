package cn.tolim.brainid.mgt.pojo.update.app;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Group update request")
public class AppGroupUpdateParam implements Serializable {

  @Schema(description = "Group ID")
  @NotNull(message = "{validation.mgt.id.required}")
  private String id;

  @Schema(description = "Group name")
  private String name;

  @Schema(description = "Group code")
  private String code;

  @Schema(description = "Remark")
  private String remark;
}
