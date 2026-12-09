package cn.tolim.brainid.mgt.pojo.update.setting;

import static io.swagger.v3.oas.annotations.media.Schema.AccessMode.READ_ONLY;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Update Administrator request")
public class RoleUpdateParam implements Serializable {
  @Serial private static final long serialVersionUID = 6021548372386059064L;

  @Schema(accessMode = READ_ONLY)
  @NotBlank(message = "ID must not be empty")
  private String id;

  @Schema(description = "Name")
  @NotEmpty(message = "Name must not be empty")
  private String name;

  @NotEmpty(message = "Code must not be empty")
  @Schema(description = "Code")
  private String code;

  @Schema(description = "Remark")
  private String remark;
}
