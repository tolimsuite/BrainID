package cn.tolim.brainid.audit.entity;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import cn.tolim.brainid.support.security.userdetails.UserType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serial;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@ToString
@RequiredArgsConstructor
@Accessors(chain = true)
@Entity
@Table(name = "brainid_audit")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AuditEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = -3119319193111206582L;

  public static final String EVENT_TYPE_FIELD_NAME = "eventType";

  public static final String ACTOR_ID_FIELD_NAME = "actorId";

  public static final String EVENT_TIME_FIELD_NAME = "eventTime";

  @Column(name = "request_id")
  private String requestId;

  @Column(name = "session_id")
  private String sessionId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "target_")
  private List<Target> targets;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "user_agent")
  private UserAgent userAgent;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "geo_location")
  private GeoLocation geoLocation;

  @Column(name = "event_type")
  private EventType eventType;

  @Column(name = "event_param")
  private String eventParam;

  @Column(name = "event_content")
  private String eventContent;

  @Column(name = "event_result")
  private String eventResult;

  @Column(name = "event_time")
  private LocalDateTime eventTime;

  @Column(name = "event_status")
  private EventStatus eventStatus;

  @Column(name = "actor_id")
  private String actorId;

  @Column(name = "actor_type")
  private UserType actorType;

  @Column(name = "actor_auth_type")
  private String actorAuthType;
}
