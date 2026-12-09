package cn.tolim.brainid.mgt.pojo.update.account;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Update User group request")
public class UserGroupUpdateParam implements Serializable {
  @Serial private static final long serialVersionUID = -6616249172773611157L;

  @Schema(description = "User group ID")
  @NotBlank(message = "User group ID must not be empty")
  private String id;

  @Schema(description = "User group name")
  @NotBlank(message = "User group name must not be empty")
  private String name;

  @Schema(description = "User group code")
  @NotBlank(message = "User group code must not be empty")
  private String code;

  @Schema(description = "Remark")
  private String remark;
}
