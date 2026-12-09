package cn.tolim.brainid.communal.entity.app;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.hibernate.annotations.SoftDelete;

@Getter
@Setter
@ToString
@Entity
@Accessors(chain = true)
@Table(name = "brainid_app_access_policy")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AppAccessPolicyEntity extends BaseEntity {

  @Column(name = "app_id")
  private String appId;

  @Column(name = "subject_id")
  private String subjectId;

  @Column(name = "subject_type")
  private AppPolicySubjectType subjectType;

  @Column(name = "is_enabled")
  private Boolean enabled;
}
