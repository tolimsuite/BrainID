package cn.tolim.brainid.mgt.pojo.result.setting;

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
@Schema(description = "Administrator list response")
public class AdministratorListResult implements Serializable {

  @Serial private static final long serialVersionUID = 3320953184046791392L;

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Username")
  private String username;

  @Parameter(description = "Email")
  private String email;

  @Parameter(description = "Phone number")
  private String phone;

  @Parameter(description = "Avatar URL")
  private String avatar;

  @Parameter(description = "Status")
  private String status;

  @Parameter(description = "Phone number is valid")
  private Boolean phoneVerified;

  @Parameter(description = "Email is valid")
  private Boolean emailVerified;

  @Parameter(description = "Authentication count")
  private Long authTotal;

  @Parameter(description = "Last authentication IP")
  private String lastAuthIp;

  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  @Parameter(description = "Last authentication time")
  private LocalDateTime lastAuthTime;

  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  @Parameter(description = "Last modified time")
  private LocalDateTime updateTime;

  @Parameter(description = "Remark")
  private String remark;

  @Parameter(description = "Initialized administrator")
  private Boolean initialized;
}
