package cn.tolim.brainid.mgt.pojo.update.user;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Prepare forgot password")
public class PrepareForgetPasswordRequest implements Serializable {

  @Serial private static final long serialVersionUID = 5681761697876754482L;

  @NotEmpty(message = "{validation.mgt.email_or_phone.required}")
  @Parameter(description = "Verification code recipient (email or phone)")
  private String recipient;

  @NotEmpty(message = "{validation.mgt.verification_code.required}")
  @Parameter(description = "Verification code")
  private String code;
}
