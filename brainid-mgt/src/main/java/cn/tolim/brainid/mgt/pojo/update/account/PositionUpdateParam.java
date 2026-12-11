package cn.tolim.brainid.mgt.pojo.update.account;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Position update request")
public class PositionUpdateParam implements Serializable {
  @Serial private static final long serialVersionUID = -6616249172773611157L;

  @Schema(description = "Position ID")
  @NotBlank(message = "{validation.mgt.position_id.required}")
  private String id;

  @Schema(description = "Position name")
  @NotBlank(message = "{validation.mgt.position_name.required}")
  private String name;

  @Schema(description = "Remark")
  private String remark;
}
