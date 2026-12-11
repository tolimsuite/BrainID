package cn.tolim.brainid.openapi.pojo.save;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Create app account request")
public class AppAccountCreateParam {

  @Schema(description = "Application ID")
  @NotNull(message = "{validation.open_api.application_id.required}")
  private String appId;

  @Schema(description = "User ID")
  @NotNull(message = "{validation.open_api.user_id.required}")
  private String userId;

  @Schema(description = "Account name")
  @NotBlank(message = "{validation.open_api.account.required}")
  private String account;

  @Schema(description = "Default")
  private Boolean defaulted;
}
