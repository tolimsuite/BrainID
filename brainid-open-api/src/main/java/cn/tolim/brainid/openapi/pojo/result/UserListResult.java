package cn.tolim.brainid.openapi.pojo.result;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@Schema(description = "Paginated user response")
public class UserListResult implements Serializable {

  @Serial private static final long serialVersionUID = 3320953184046791392L;

  @Schema(description = "User ID")
  private String id;

  @Schema(description = "Username")
  private String username;

  @Schema(description = "Full name")
  private String fullName;

  @Schema(description = "Email")
  private String email;

  @Schema(description = "Phone number")
  private String phone;

  @Schema(description = "Avatar URL")
  private String avatar;

  @Schema(description = "Status")
  private String status;

  @Schema(description = "Email verified")
  private Boolean emailVerified;

  @Schema(description = "Phone verified")
  private Boolean phoneVerified;

  @Schema(description = "Authentication count")
  private Long authTotal;

  @Schema(description = "Data origin")
  private String dataOrigin;

  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  @Schema(description = "Last authentication time")
  private LocalDateTime lastAuthTime;

  @Schema(description = "Organization directory")
  private String orgDisplayPath;

  @Schema(description = "Last password change time")
  private LocalDateTime lastUpdatePasswordTime;
}
