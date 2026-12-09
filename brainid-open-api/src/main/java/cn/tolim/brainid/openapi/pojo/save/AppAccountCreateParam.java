package cn.tolim.brainid.openapi.pojo.save;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Create app account request")
public class AppAccountCreateParam {

  @Schema(description = "Application ID")
  @NotNull(message = "Application ID must not be null")
  private String appId;

  @Schema(description = "User ID")
  @NotNull(message = "User ID must not be null")
  private String userId;

  @Schema(description = "Account name")
  @NotBlank(message = "Account name must not be blank")
  private String account;

  @Schema(description = "Default")
  private Boolean defaulted;
}
