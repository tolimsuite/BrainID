package cn.tolim.brainid.portal.pojo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Bind identity provider request")
public class AccountBindIdpRequest implements Serializable {

  @Serial private static final long serialVersionUID = -6222816278396139727L;

  @NotBlank(message = "Username must not be empty")
  @Schema(description = "Username")
  private String username;

  @NotBlank(message = "Password must not be empty")
  @Schema(description = "Password")
  private String password;
}
