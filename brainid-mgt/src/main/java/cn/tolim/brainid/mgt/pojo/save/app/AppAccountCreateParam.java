package cn.tolim.brainid.mgt.pojo.save.app;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Create app account request")
public class AppAccountCreateParam {

  @Schema(description = "App ID")
  @NotNull(message = "App ID must not be empty")
  private String appId;

  @Schema(description = "User ID")
  @NotNull(message = "User ID must not be empty")
  private String userId;

  @Schema(description = "Account name")
  @NotBlank(message = "Account name must not be empty")
  private String account;

  @Schema(description = "Account password")
  private String password;

  @Schema(description = "Default")
  private Boolean defaulted;
}
