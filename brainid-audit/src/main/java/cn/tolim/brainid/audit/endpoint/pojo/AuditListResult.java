package cn.tolim.brainid.audit.endpoint.pojo;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import cn.tolim.brainid.audit.entity.GeoLocation;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.entity.UserAgent;
import cn.tolim.brainid.audit.enums.EventStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "Audit log list response")
public class AuditListResult implements Serializable {

  @Schema(description = "ID")
  private String id;

  @Schema(description = "Username")
  private String username;

  @Schema(description = "UserID")
  private String userId;

  @Schema(description = "UserType")
  private String userType;

  @Schema(description = "User agent")
  private UserAgent userAgent;

  @Schema(description = "Geolocation")
  private GeoLocation geoLocation;

  @Schema(description = "Event type")
  private String eventType;

  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  @Schema(description = "Event time")
  private LocalDateTime eventTime;

  @Schema(description = "Event status")
  private EventStatus eventStatus;

  @Schema(description = "Target")
  private List<Target> targets;
}
