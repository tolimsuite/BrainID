package cn.tolim.brainid.mgt.pojo.result.authn;

import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicySubjectType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Authentication policy subject condition")
public class AuthenticationPolicySubjectResult {

  @Schema(description = "Subject type")
  private AuthenticationPolicySubjectType subjectType;

  @Schema(description = "Subject ID")
  private String subjectId;
}
