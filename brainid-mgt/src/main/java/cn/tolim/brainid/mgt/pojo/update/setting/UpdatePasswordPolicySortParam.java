package cn.tolim.brainid.mgt.pojo.update.setting;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Password policy order update request")
public class UpdatePasswordPolicySortParam implements Serializable {

  @Parameter(description = "ID")
  @NotNull(message = "{validation.mgt.id.required}")
  private String id;

  @Parameter(description = "Priority")
  @NotNull(message = "{validation.mgt.priority.required}")
  private Integer order;
}
