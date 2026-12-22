package cn.tolim.brainid.communal.entity.authn;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serial;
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
@Table(name = "brainid_authentication_policy_regions")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AuthenticationPolicyRegionEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = 8661748274271003851L;

  @Column(name = "policy_id")
  private String policyId;

  @Column(name = "region_code")
  private String regionCode;
}
