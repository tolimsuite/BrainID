package cn.tolim.brainid.communal.entity.account;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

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
@Accessors(chain = true)
@Entity
@Table(name = "brainid_user_group_member")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class UserGroupMemberEntity extends BaseEntity {

  @Column(name = "group_id")
  private String groupId;

  @Column(name = "user_id")
  private String userId;
}
