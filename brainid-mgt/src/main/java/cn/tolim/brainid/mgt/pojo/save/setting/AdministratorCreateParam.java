package cn.tolim.brainid.mgt.pojo.save.setting;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Create Administrator request")
public class AdministratorCreateParam implements Serializable {

  @Schema(description = "Existing user id")
  @NotEmpty(message = "{validation.mgt.administrator.user_id.required}")
  private String userId;
}
