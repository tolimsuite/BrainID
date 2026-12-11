package cn.tolim.brainid.mgt.pojo.save.setting;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Create Administrator request")
public class AdministratorCreateParam implements Serializable {

  @Schema(description = "Username")
  @NotEmpty(message = "{validation.mgt.username.required}")
  private String username;

  @Schema(description = "Email")
  private String email;

  @Schema(description = "Phone number")
  private String phone;

  @Schema(description = "Password")
  private String password;

  @Schema(description = "Remark")
  private String remark;
}
