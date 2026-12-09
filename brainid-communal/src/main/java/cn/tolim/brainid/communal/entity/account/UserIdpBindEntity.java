package cn.tolim.brainid.communal.entity.account;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.*;
import java.io.Serial;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.hibernate.annotations.SoftDelete;

@Accessors(chain = true)
@Getter
@Setter
@ToString
@Entity
@Table(name = "brainid_user_idp_bind")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class UserIdpBindEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = -14364708756807242L;

  @Column(name = "user_id")
  private String userId;

  @ManyToOne
  @JoinColumn(name = "third_party_user_id")
  @ToString.Exclude
  private ThirdPartyUserEntity thirdPartyUser;

  @Column(name = "bind_time")
  private LocalDateTime bindTime;
}
