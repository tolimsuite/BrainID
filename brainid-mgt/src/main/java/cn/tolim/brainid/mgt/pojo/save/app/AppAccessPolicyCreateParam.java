package cn.tolim.brainid.mgt.pojo.save.app;

import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "App access policy create parameters")
public class AppAccessPolicyCreateParam {

  @Schema(description = "App ID")
  @NotNull(message = "App ID must not be empty")
  private String appId;

  @Schema(description = "Subject")
  @NotNull(message = "Subject must not be empty")
  private List<String> subjectIds;

  @Schema(description = "Subject type")
  @NotNull(message = "Subject type must not be empty")
  private AppPolicySubjectType subjectType;
}
