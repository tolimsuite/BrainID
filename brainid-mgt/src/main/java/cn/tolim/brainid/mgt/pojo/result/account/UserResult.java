package cn.tolim.brainid.mgt.pojo.result.account;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Schema(description = "User response by ID")
public class UserResult implements Serializable {
  @Serial private static final long serialVersionUID = -5144879825451360221L;

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Username")
  private String username;

  @Schema(description = "User type")
  private String userType;

  @Parameter(description = "Email")
  private String email;

  @Parameter(description = "Phone number")
  private String phone;

  @Parameter(description = "Avatar URL")
  private String avatar;

  @Parameter(description = "Status")
  private String status;

  @Parameter(description = "Full name")
  private String fullName;

  @Parameter(description = "Nickname")
  private String nickName;

  @Parameter(description = "ID card number")
  private String idCard;

  @Parameter(description = "Address")
  private String address;

  @Parameter(description = "Authentication count")
  private String authTotal;

  @Parameter(description = "Last login IP")
  private String lastAuthIp;

  @Parameter(description = "Last authentication time")
  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime lastAuthTime;

  @Parameter(description = "Data origin")
  private String dataOrigin;

  @Parameter(description = "Phone number is valid")
  private Boolean phoneVerified;

  @Parameter(description = "Email is valid")
  private Boolean emailVerified;

  @Parameter(description = "External ID")
  private String externalId;

  @Parameter(description = "Expiration time")
  private LocalDate expireDate;

  @Parameter(description = "Created time")
  private LocalDateTime createTime;

  @Parameter(description = "Updated time")
  private LocalDateTime updateTime;

  @Parameter(description = "Remark")
  private String remark;
}
