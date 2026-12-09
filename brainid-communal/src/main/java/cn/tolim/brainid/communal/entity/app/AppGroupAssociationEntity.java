package cn.tolim.brainid.communal.entity.app;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.hibernate.annotations.SoftDelete;

@Getter
@Setter
@ToString
@Accessors(chain = true)
@Entity
@Table(name = "brainid_app_group_association")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AppGroupAssociationEntity extends BaseEntity {

  @Column(name = "group_id")
  private String groupId;

  @ManyToOne
  @JoinColumn(name = "app_id")
  private AppEntity app;
}
