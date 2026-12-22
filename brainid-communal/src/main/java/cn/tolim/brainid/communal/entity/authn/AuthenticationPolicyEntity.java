package cn.tolim.brainid.communal.entity.authn;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyEffect;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyRegionScope;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyTimeScope;
import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicyUserScope;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.io.Serial;
import java.time.Instant;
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
@Table(name = "brainid_authentication_policies")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AuthenticationPolicyEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = 4870024346585973631L;

  @Column(name = "name_")
  private String name;

  @Column(name = "priority_")
  private Integer priority;

  @Enumerated(EnumType.STRING)
  @Column(name = "effect_")
  private AuthenticationPolicyEffect effect;

  @Enumerated(EnumType.STRING)
  @Column(name = "user_scope")
  private AuthenticationPolicyUserScope userScope;

  @Enumerated(EnumType.STRING)
  @Column(name = "time_scope")
  private AuthenticationPolicyTimeScope timeScope;

  @Column(name = "start_time")
  private Instant startTime;

  @Column(name = "end_time")
  private Instant endTime;

  @Enumerated(EnumType.STRING)
  @Column(name = "region_scope")
  private AuthenticationPolicyRegionScope regionScope;

  @Column(name = "require_mfa")
  private Boolean requireMfa;

  @Column(name = "is_enabled")
  private Boolean enabled;
}
