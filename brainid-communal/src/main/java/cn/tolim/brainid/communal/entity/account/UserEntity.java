package cn.tolim.brainid.communal.entity.account;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import cn.tolim.brainid.communal.entity.account.converter.UserTypeConverter;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Objects;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.hibernate.Hibernate;
import org.hibernate.annotations.SoftDelete;
import org.springframework.security.core.GrantedAuthority;

@Getter
@Setter
@ToString
@Accessors(chain = true)
@Entity
@Table(name = "brainid_user")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class UserEntity extends BaseEntity {

  public static final String USERNAME_FIELD_NAME = "username";

  public static final String PHONE_FIELD_NAME = "phone";

  public static final String EMAIL_FIELD_NAME = "email";

  public static final String USER_TYPE_FIELD_NAME = "userType";

  @Column(name = "username_")
  private String username;

  @Convert(converter = UserTypeConverter.class)
  @Column(name = "user_type")
  private UserType userType;

  @Column(name = "password_")
  private String password;

  @Column(name = "email_")
  private String email;

  @Column(name = "phone_")
  private String phone;

  @Column(name = "phone_area_code")
  private String phoneAreaCode;

  @Column(name = "full_name")
  private String fullName;

  @Column(name = "nick_name")
  private String nickName;

  @Column(name = "avatar_")
  private String avatar;

  @Column(name = "status_")
  private UserStatus status;

  @Column(name = "data_origin")
  private String dataOrigin;

  @Column(name = "identity_source_id")
  private String identitySourceId;

  @Column(name = "email_verified")
  private Boolean emailVerified;

  @Column(name = "phone_verified")
  private Boolean phoneVerified;

  @Column(name = "auth_total")
  private Long authTotal;

  @Column(name = "last_auth_ip")
  private String lastAuthIp;

  @Column(name = "last_auth_time")
  private LocalDateTime lastAuthTime;

  @Column(name = "lock_expired_time")
  private LocalDateTime lockExpiredTime;

  @Column(name = "need_change_password")
  private Boolean needChangePassword;

  @Column(name = "expand_")
  private String expand;

  @Column(name = "external_id")
  private String externalId;

  @Column(name = "expire_date")
  private LocalDate expireDate;

  @Column(name = "last_update_password_time")
  private LocalDateTime lastUpdatePasswordTime;

  @Transient @JsonIgnore private String passwordPlainText;

  public Boolean isLocked() {
    return UserStatus.LOCKED.equals(this.getStatus())
        || UserStatus.PASSWORD_EXPIRED_LOCKED.equals(this.getStatus())
        || UserStatus.EXPIRED_LOCKED.equals(this.getStatus());
  }

  public Boolean isDisabled() {
    return UserStatus.DISABLED.equals(this.getStatus());
  }

  public UserDetails toUserDetails(Collection<GrantedAuthority> authorities) {

    UserDetails userDetails =
        new UserDetails(
            String.valueOf(this.getId()),
            this.getUsername(),
            this.getPassword(),
            this.getUserType() == null ? UserType.USER : this.getUserType(),
            !isDisabled(),
            true,
            true,
            !isLocked(),
            authorities);
    userDetails.setPhone(this.getPhone());
    userDetails.setAvatar(this.getAvatar());
    userDetails.setEmail(this.getEmail());
    userDetails.setPhoneAreaCode(this.getPhoneAreaCode());
    userDetails.setPhoneVerified(this.getPhoneVerified());
    userDetails.setEmailVerified(this.getEmailVerified());
    userDetails.setLastUpdatePasswordTime(this.getLastUpdatePasswordTime());
    userDetails.setFullName(this.getFullName());
    userDetails.setNeedChangePassword(this.getNeedChangePassword());
    userDetails.setExternalId(this.getExternalId());
    userDetails.setExpireDate(this.getExpireDate());
    userDetails.setUpdateTime(this.getUpdateTime());
    userDetails.setNickName(this.getNickName());

    return userDetails;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) {
      return false;
    }
    UserEntity user = (UserEntity) o;
    return getId() != null && Objects.equals(getId(), user.getId());
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
