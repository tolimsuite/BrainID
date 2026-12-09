package cn.tolim.brainid.communal.entity.identitysource;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.SyncStatus;
import cn.tolim.brainid.communal.enums.TriggerType;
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
@Table(name = "brainid_identity_source_sync_history")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class IdentitySourceSyncHistoryEntity extends BaseEntity {

  public static final String IDENTITY_SOURCE_ID_FIELD_NAME = "identitySourceId";

  public static final String TRIGGER_TYPE_FIELD_NAME = "triggerType";

  public static final String OBJECT_TYPE_FIELD_NAME = "objectType";

  public static final String STATUS_FIELD_NAME = "status";

  @Column(name = "batch_")
  private String batch;

  @Column(name = "identity_source_id")
  private String identitySourceId;

  @Column(name = "created_count")
  private Integer createdCount;

  @Column(name = "updated_count")
  private Integer updatedCount;

  @Column(name = "deleted_count")
  private Integer deletedCount;

  @Column(name = "skipped_count")
  private Integer skippedCount;

  @Column(name = "start_time")
  private LocalDateTime startTime;

  @Column(name = "end_time")
  private LocalDateTime endTime;

  @Column(name = "object_type")
  private IdentitySourceObjectType objectType;

  @Column(name = "trigger_type")
  private TriggerType triggerType;

  @Column(name = "status_")
  private SyncStatus status;
}
