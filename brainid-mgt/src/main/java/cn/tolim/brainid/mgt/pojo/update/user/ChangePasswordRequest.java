package cn.tolim.brainid.mgt.pojo.update.user;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Change password request")
public class ChangePasswordRequest implements Serializable {

  @Serial private static final long serialVersionUID = 5681761697876754485L;

  @NotEmpty(message = "New password must not be empty")
  @Parameter(description = "New password")
  private String newPassword;

  @NotEmpty(message = "Current password must not be empty")
  @Parameter(description = "Current password")
  private String oldPassword;
}
