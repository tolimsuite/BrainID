package cn.tolim.brainid.openapi.pojo.result;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Schema(description = "User detail response")
public class UserResult implements Serializable {
  @Serial private static final long serialVersionUID = -5144879825451360221L;

  @Schema(description = "ID")
  private String id;

  @Schema(description = "Username")
  private String username;

  @Schema(description = "Email")
  private String email;

  @Schema(description = "Phone number")
  private String phone;

  @Schema(description = "Avatar URL")
  private String avatar;

  @Schema(description = "Status")
  private String status;

  @Schema(description = "Full name")
  private String fullName;

  @Schema(description = "Nickname")
  private String nickName;

  @Schema(description = "ID card number")
  private String idCard;

  @Schema(description = "Address")
  private String address;

  @Schema(description = "Authentication count")
  private String authTotal;

  @Schema(description = "Last login IP")
  private String lastAuthIp;

  @Schema(description = "Last authentication time")
  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime lastAuthTime;

  @Schema(description = "Data origin")
  private String dataOrigin;

  @Schema(description = "Phone verification valid")
  private Boolean phoneVerified;

  @Schema(description = "Email verification valid")
  private Boolean emailVerified;

  @Schema(description = "External ID")
  private String externalId;

  @Schema(description = "Expiration time")
  private LocalDate expireDate;

  @Schema(description = "Created at")
  private LocalDateTime createTime;

  @Schema(description = "Updated at")
  private LocalDateTime updateTime;

  @Schema(description = "Remark")
  private String remark;
}
