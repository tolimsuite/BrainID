package cn.tolim.brainid.mgt.pojo.result.account;

import cn.tolim.brainid.audit.enums.EventStatus;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Schema(description = "User login audit response")
public class UserLoginAuditListResult {

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "App name")
  private String appName;

  @Parameter(description = "Client IP")
  private String clientIp;

  @Parameter(description = "Operating system")
  private String platform;

  @Parameter(description = "Browser")
  private String browser;

  @Parameter(description = "Location")
  private String location;

  @Parameter(description = "Event status")
  private EventStatus eventStatus;

  @Parameter(description = "Event time")
  private LocalDateTime eventTime;
}
