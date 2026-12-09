package cn.tolim.brainid.mgt.pojo.result.setting;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Schema(description = "Get administrator by ID")
@Data
public class AdministratorResult implements Serializable {

  @Serial private static final long serialVersionUID = 2578080414501381607L;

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

  @Parameter(description = "Last authentication time")
  private LocalDateTime lastAuthTime;

  @Parameter(description = "Initialized administrator")
  private Boolean initialized;

  @Parameter(description = "Remark")
  private String remark;
}
