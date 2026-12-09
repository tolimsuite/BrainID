package cn.tolim.brainid.communal.entity.identitysource;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.SyncStatus;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceActionType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceObjectType;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.hibernate.annotations.SoftDelete;

@Getter
@Setter
@ToString
@Entity
@Accessors(chain = true)
@NoArgsConstructor
@Table(name = "brainid_identity_source_event_record")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class IdentitySourceEventRecordEntity extends BaseEntity {

  public static final String IDENTITY_SOURCE_ID_FIELD_NAME = "identitySourceId";

  public static final String ACTION_TYPE_FIELD_NAME = "actionType";

  public static final String OBJECT_TYPE_FIELD_NAME = "objectType";

  public static final String STATUS_FIELD_NAME = "status";

  @Column(name = "identity_source_id")
  private String identitySourceId;

  @Column(name = "action_type")
  private IdentitySourceActionType actionType;

  @Column(name = "object_id")
  private String objectId;

  @Column(name = "object_name")
  private String objectName;

  @Column(name = "object_type")
  private IdentitySourceObjectType objectType;

  @Column(name = "event_time")
  private LocalDateTime eventTime;

  @Column(name = "status_")
  private SyncStatus status;

  @Column(name = "desc_")
  private String desc;
}
