package cn.tolim.brainid.openapi.pojo.result;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Schema(description = "App account list result")
public class AppAccountListResult {

  @Schema(description = "id")
  private String id;

  @Schema(description = "Application ID")
  private String appId;

  @Schema(description = "Application name")
  private String appName;

  @Schema(description = "Application template")
  private String appTemplate;

  @Schema(description = "Application protocol")
  private String appProtocol;

  @Schema(description = "Application type")
  private String appType;

  @Schema(description = "User ID")
  private String userId;

  @Schema(description = "Username")
  private String username;

  @Schema(description = "Account name")
  private String account;

  @Schema(description = "Created at")
  private LocalDateTime createTime;
}
