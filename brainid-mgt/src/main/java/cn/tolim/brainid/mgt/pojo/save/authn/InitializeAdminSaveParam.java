package cn.tolim.brainid.mgt.pojo.save.authn;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Initialize Administrator request")
public class InitializeAdminSaveParam implements Serializable {

  @Serial private static final long serialVersionUID = -6383799540993308458L;

  @Schema(description = "Username")
  @NotBlank(message = "Username must not be empty")
  private String username;

  @Schema(description = "Password")
  @NotBlank(message = "Password must not be empty")
  private String password;

  @Schema(description = "Confirm password")
  @NotBlank(message = "Confirm password must not be empty")
  private String confirmPassword;

  @Schema(description = "Email")
  @Email(message = "Invalid email format")
  @NotBlank(message = "Email must not be empty")
  private String email;
}
