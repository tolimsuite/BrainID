package cn.tolim.brainid.mgt.pojo.result.authn;

import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyEffect;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyRegionScope;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyTimeScope;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyUserScope;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "Authentication policy")
public class AuthenticationPolicyResult {

  @Schema(description = "Policy ID")
  private String id;

  @Schema(description = "Policy name")
  private String name;

  @Schema(description = "Policy description")
  private String description;

  @Schema(description = "Evaluation priority, lower values are evaluated first")
  private Integer priority;

  @Schema(description = "Policy effect")
  private AuthenticationPolicyEffect effect;

  @Schema(description = "User scope")
  private AuthenticationPolicyUserScope userScope;

  @Schema(description = "Included user, user group or organization conditions")
  private List<AuthenticationPolicySubjectResult> subjects;

  @Schema(description = "Excluded user IDs")
  private List<String> excludedUserIds;

  @Schema(description = "Time scope")
  private AuthenticationPolicyTimeScope timeScope;

  @Schema(description = "Start of the valid time range")
  private Instant startTime;

  @Schema(description = "End of the valid time range")
  private Instant endTime;

  @Schema(description = "Region scope")
  private AuthenticationPolicyRegionScope regionScope;

  @Schema(description = "Region codes")
  private List<String> regionCodes;

  @Schema(description = "Whether MFA is required")
  private Boolean requireMfa;

  @Schema(description = "Enabled")
  private Boolean enabled;

  @Schema(description = "Created time")
  private LocalDateTime createTime;

  @Schema(description = "Updated time")
  private LocalDateTime updateTime;
}
