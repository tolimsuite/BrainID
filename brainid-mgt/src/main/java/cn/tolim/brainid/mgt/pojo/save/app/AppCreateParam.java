package cn.tolim.brainid.mgt.pojo.save.app;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "App save request")
public class AppCreateParam implements Serializable {

  @NotBlank(message = "{validation.mgt.app_name.required}")
  @Schema(description = "App name")
  private String name;

  @NotNull(message = "{validation.mgt.app_template.required}")
  @Schema(description = "App template")
  private String template;

  @Schema(description = "App icon")
  private String icon;

  @Schema(description = "Remark")
  private String remark;

  @Schema(description = "App group")
  private List<String> groupIds;
}
