package cn.tolim.brainid.communal.entity.authn;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.authn.AuthenticationPolicySubjectType;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "brainid_authentication_policy_subjects")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AuthenticationPolicySubjectEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = -3044181435457836712L;

  @Column(name = "policy_id")
  private String policyId;

  @Enumerated(EnumType.STRING)
  @Column(name = "subject_type")
  private AuthenticationPolicySubjectType subjectType;

  @Column(name = "subject_id")
  private String subjectId;

  @Column(name = "excluded")
  private Boolean excluded;
}
