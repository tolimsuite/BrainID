package cn.tolim.brainid.portal.pojo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Create app account request")
public class AppAccountRequest {

  @Schema(description = "App ID")
  @NotNull(message = "{validation.portal.app_id.required}")
  private String appId;

  @Schema(description = "Account name")
  @NotBlank(message = "{validation.portal.app_account_name.required}")
  private String account;

  @Schema(description = "Account password")
  private String password;

  @Column(name = "default_")
  private Boolean defaulted;
}
