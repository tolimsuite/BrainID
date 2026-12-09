package cn.tolim.brainid.communal.entity.account;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serial;
import java.util.Objects;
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
@Table(name = "brainid_third_party_user")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class ThirdPartyUserEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = 3716649301707341983L;

  @Column(name = "open_id")
  private String openId;

  @Column(name = "union_id")
  public String unionId;

  @Column(name = "idp_id")
  private String idpId;

  @Column(name = "idp_type")
  private String idpType;

  @Column(name = "email_")
  private String email;

  @Column(name = "state_code")
  private String stateCode;

  @Column(name = "mobile_")
  private String mobile;

  @Column(name = "nick_name")
  private String nickName;

  @Column(name = "avatar_url")
  private String avatarUrl;

  @Column(name = "addition_info")
  private String additionInfo;

  public boolean equals(ThirdPartyUserEntity that) {
    if (this == that) {
      return true;
    }
    if (that == null || getClass() != that.getClass()) {
      return false;
    }
    return Objects.equals(openId, that.openId)
        && Objects.equals(unionId, that.unionId)
        && Objects.equals(idpId, that.idpId)
        && Objects.equals(idpType, that.idpType)
        && Objects.equals(email, that.email)
        && Objects.equals(stateCode, that.stateCode)
        && Objects.equals(mobile, that.mobile)
        && Objects.equals(nickName, that.nickName)
        && Objects.equals(avatarUrl, that.avatarUrl)
        && Objects.equals(additionInfo, that.additionInfo);
  }
}
