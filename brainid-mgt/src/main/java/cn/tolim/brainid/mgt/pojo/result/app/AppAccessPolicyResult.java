package cn.tolim.brainid.mgt.pojo.result.app;

import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Schema(description = "App access policy response")
public class AppAccessPolicyResult {

  @Schema(description = "id")
  private String id;

  @Schema(description = "App ID")
  private String appId;

  @Schema(description = "App name")
  private String appName;

  @Schema(description = "App icon")
  private String appIcon;

  @Schema(description = "App template")
  private String appTemplate;

  @Schema(description = "App protocol")
  private String appProtocol;

  @Schema(description = "App type")
  private String appType;

  @Schema(description = "Subject ID")
  private String subjectId;

  @Schema(description = "Subject")
  private String subjectName;

  @Schema(description = "Subject type")
  private AppPolicySubjectType subjectType;

  @Schema(description = "Enabled")
  private Boolean enabled;

  @Schema(description = "Added time")
  private LocalDateTime createTime;
}
