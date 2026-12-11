package cn.tolim.brainid.audit.endpoint.pojo;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.type.EventType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.format.annotation.DateTimeFormat;

@Data
@Schema(description = "Audit log list query")
@ParameterObject
public class AuditListQuery implements Serializable {

  @Parameter(description = "Username")
  private String username;

  @Parameter(description = "Audit type")
  private List<EventType> eventType;

  @NotNull(message = "{validation.audit.user_type.required}")
  @Parameter(description = "UserType")
  private String userType;

  @Parameter(description = "Event status")
  private EventStatus eventStatus;

  @Parameter(description = "Event start time")
  @DateTimeFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime startEventTime;

  @Parameter(description = "Event end time")
  @DateTimeFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime endEventTime;
}
