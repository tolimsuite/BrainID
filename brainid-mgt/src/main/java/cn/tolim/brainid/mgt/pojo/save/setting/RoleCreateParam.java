package cn.tolim.brainid.mgt.pojo.save.setting;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Role create request")
public class RoleCreateParam implements Serializable {

  @Schema(description = "Name")
  @NotEmpty(message = "{validation.mgt.name.required}")
  private String name;

  @NotEmpty(message = "{validation.mgt.code.required}")
  @Schema(description = "Code")
  private String code;

  @Schema(description = "Remark")
  private String remark;
}
