package cn.tolim.brainid.mgt.pojo.result.account;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@Schema(description = "User page response")
public class UserListResult implements Serializable {

  @Serial private static final long serialVersionUID = 3320953184046791392L;

  @Parameter(description = "User ID")
  private String id;

  @Parameter(description = "Username")
  private String username;

  @Schema(description = "User type")
  private String userType;

  @Parameter(description = "Full name")
  private String fullName;

  @Parameter(description = "Email")
  private String email;

  @Parameter(description = "Phone number")
  private String phone;

  @Parameter(description = "Avatar URL")
  private String avatar;

  @Parameter(description = "Status")
  private String status;

  @Parameter(description = "Email verification")
  private Boolean emailVerified;

  @Parameter(description = "Phone verification")
  private Boolean phoneVerified;

  @Parameter(description = "Authentication count")
  private Long authTotal;

  @Parameter(description = "Data origin")
  private String dataOrigin;

  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  @Parameter(description = "Last authentication time")
  private LocalDateTime lastAuthTime;

  @Parameter(description = "Organization path")
  private String orgDisplayPath;

  @Parameter(description = "Last password change time")
  private LocalDateTime lastUpdatePasswordTime;
}
