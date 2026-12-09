package cn.tolim.brainid.mgt.pojo.update.user;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Change email request")
public class ChangeEmailRequest implements Serializable {

  @Serial private static final long serialVersionUID = 5681761697876754485L;

  @NotEmpty(message = "OTP code must not be empty")
  @Parameter(description = "OTP")
  private String otp;

  @NotEmpty(message = "Email must not be empty")
  @Parameter(description = "Email")
  private String email;
}
