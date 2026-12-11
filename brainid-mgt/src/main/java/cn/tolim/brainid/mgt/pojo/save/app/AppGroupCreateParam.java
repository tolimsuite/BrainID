package cn.tolim.brainid.mgt.pojo.save.app;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "App group save request")
public class AppGroupCreateParam implements Serializable {

  @NotBlank(message = "{validation.mgt.group_name.required}")
  @Schema(description = "Group name")
  private String name;

  @NotBlank(message = "{validation.mgt.group_code.required}")
  @Schema(description = "Group code")
  private String code;

  @Schema(description = "Remark")
  private String remark;
}
