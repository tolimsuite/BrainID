package cn.tolim.brainid.mgt.pojo.save.authn;

import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicySubjectType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Authentication policy subject condition")
public class AuthenticationPolicySubjectParam {

  @NotNull(message = "{validation.mgt.authentication_policy.subject_type.required}")
  @Schema(description = "Subject type")
  private AuthenticationPolicySubjectType subjectType;

  @NotBlank(message = "{validation.mgt.authentication_policy.subject_id.required}")
  @Size(max = 64, message = "{validation.mgt.authentication_policy.subject_id.size}")
  @Schema(description = "Subject ID")
  private String subjectId;
}
