package cn.tolim.brainid.mgt.pojo.result.app;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Schema(description = "App account list response")
public class AppAccountListResult {

  @Schema(description = "id")
  private String id;

  @Schema(description = "App ID")
  private String appId;

  @Schema(description = "App name")
  private String appName;

  @Schema(description = "App template")
  private String appTemplate;

  @Schema(description = "App protocol")
  private String appProtocol;

  @Schema(description = "App type")
  private String appType;

  @Schema(description = "User ID")
  private String userId;

  @Schema(description = "User name")
  private String username;

  @Schema(description = "Account name")
  private String account;

  @Schema(description = "Added time")
  private LocalDateTime createTime;

  @Schema(description = "Default")
  private Boolean defaulted;
}
