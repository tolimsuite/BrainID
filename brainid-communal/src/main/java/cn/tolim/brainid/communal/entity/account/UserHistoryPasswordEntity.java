package cn.tolim.brainid.communal.entity.account;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serial;
import java.time.LocalDateTime;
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
@Table(name = "brainid_user_history_password")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class UserHistoryPasswordEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = -2619231849746900857L;

  @Column(name = "user_id")
  private String userId;

  @Column(name = "password_")
  @JsonIgnore
  private String password;

  @Column(name = "change_time")
  private LocalDateTime changeTime;
}
