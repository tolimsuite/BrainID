package cn.tolim.brainid.audit.entity;

import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.type.EventType;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class Event implements Serializable {

  @Serial private static final long serialVersionUID = -1144169992714000310L;

  public static final String EVENT_TYPE = "event.type.keyword";

  public static final String EVENT_TIME = "event.time";

  public static final String EVENT_STATUS = "event.status.keyword";

  private EventType type;

  private String param;

  private String content;

  private String result;

  private LocalDateTime time;

  private EventStatus status;
}
