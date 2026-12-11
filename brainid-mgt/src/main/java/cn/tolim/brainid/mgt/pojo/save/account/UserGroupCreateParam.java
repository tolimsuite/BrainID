package cn.tolim.brainid.mgt.pojo.save.account;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Create User group request")
public class UserGroupCreateParam implements Serializable {
  @Serial private static final long serialVersionUID = -6044649488381303849L;

  @Schema(description = "User group name")
  @NotBlank(message = "{validation.mgt.user_group_name.required}")
  private String name;

  @Schema(description = "User group code")
  @NotBlank(message = "{validation.mgt.user_group_code.required}")
  private String code;

  @Schema(description = "Remark")
  private String remark;
}
