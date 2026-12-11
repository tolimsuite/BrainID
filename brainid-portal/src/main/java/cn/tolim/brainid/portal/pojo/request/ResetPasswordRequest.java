package cn.tolim.brainid.portal.pojo.request;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Reset password with the current password")
public class ResetPasswordRequest implements Serializable {

  @Serial private static final long serialVersionUID = -3123559704637747181L;

  @NotEmpty(message = "{validation.portal.new_password.required}")
  @Parameter(description = "New password")
  private String newPassword;

  @NotEmpty(message = "{validation.portal.old_password.required}")
  @Parameter(description = "Current password")
  private String oldPassword;
}
