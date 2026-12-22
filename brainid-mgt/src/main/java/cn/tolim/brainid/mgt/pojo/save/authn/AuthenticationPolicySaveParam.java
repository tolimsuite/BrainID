package cn.tolim.brainid.mgt.pojo.save.authn;

import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyEffect;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyRegionScope;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyTimeScope;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyUserScope;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "Authentication policy save parameters")
public class AuthenticationPolicySaveParam {

  @NotBlank(message = "{validation.mgt.authentication_policy.name.required}")
  @Size(max = 128, message = "{validation.mgt.authentication_policy.name.size}")
  @Schema(description = "Policy name")
  private String name;

  @Size(max = 512, message = "{validation.mgt.authentication_policy.description.size}")
  @Schema(description = "Policy description")
  private String description;

  @NotNull(message = "{validation.mgt.authentication_policy.priority.required}")
  @Min(value = 0, message = "{validation.mgt.authentication_policy.priority.range}")
  @Max(value = 10000, message = "{validation.mgt.authentication_policy.priority.range}")
  @Schema(description = "Evaluation priority, lower values are evaluated first")
  private Integer priority;

  @NotNull(message = "{validation.mgt.authentication_policy.effect.required}")
  @Schema(description = "Policy effect")
  private AuthenticationPolicyEffect effect;

  @NotNull(message = "{validation.mgt.authentication_policy.user_scope.required}")
  @Schema(description = "User scope")
  private AuthenticationPolicyUserScope userScope;

  @Valid
  @Size(max = 200, message = "{validation.mgt.authentication_policy.subject.limit}")
  @Schema(description = "Included users, user groups or organizations")
  private List<AuthenticationPolicySubjectParam> subjects;

  @Size(max = 200, message = "{validation.mgt.authentication_policy.excluded_user.limit}")
  @Schema(description = "Excluded user IDs")
  private List<@NotBlank(message = "{validation.mgt.authentication_policy.excluded_user.required}") String>
      excludedUserIds;

  @NotNull(message = "{validation.mgt.authentication_policy.time_scope.required}")
  @Schema(description = "Time scope")
  private AuthenticationPolicyTimeScope timeScope;

  @Schema(description = "Start of the valid time range")
  private Instant startTime;

  @Schema(description = "End of the valid time range")
  private Instant endTime;

  @NotNull(message = "{validation.mgt.authentication_policy.region_scope.required}")
  @Schema(description = "Region scope")
  private AuthenticationPolicyRegionScope regionScope;

  @Size(max = 20, message = "{validation.mgt.authentication_policy.region.limit}")
  @Schema(description = "Region codes")
  private List<@NotBlank(message = "{validation.mgt.authentication_policy.region.required}") String>
      regionCodes;

  @NotNull(message = "{validation.mgt.authentication_policy.require_mfa.required}")
  @Schema(description = "Whether MFA is required")
  private Boolean requireMfa;
}
