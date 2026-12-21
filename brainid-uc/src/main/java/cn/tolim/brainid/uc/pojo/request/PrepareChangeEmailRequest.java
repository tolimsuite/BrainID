package cn.tolim.brainid.uc.pojo.request;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Prepare email change request")
public class PrepareChangeEmailRequest implements Serializable {

  @Serial private static final long serialVersionUID = 5681761697876754485L;

  @NotEmpty(message = "{validation.uc.email.required}")
  @Parameter(description = "Email")
  private String email;

  @NotEmpty(message = "{validation.uc.password.required}")
  @Parameter(description = "Password")
  private String password;
}
