package cn.tolim.brainid.communal.entity.setting;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serial;
import java.time.LocalDateTime;
import java.util.Collection;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.hibernate.annotations.SoftDelete;
import org.springframework.security.core.GrantedAuthority;

@Getter
@Setter
@ToString
@Accessors(chain = true)
@Entity
@Table(name = "brainid_administrator")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AdministratorEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = -2619231849746900857L;

  public static final String USERNAME_FIELD_NAME = "username";

  public static final String PHONE_FIELD_NAME = "phone";

  public static final String EMAIL_FIELD_NAME = "email";

  @Column(name = "username_")
  private String username;

  @Column(name = "full_name")
  private String fullName;

  @Column(name = "nick_name")
  private String nickName;

  @Column(name = "password_")
  private String password;

  @Column(name = "need_change_password")
  private Boolean needChangePassword;

  @Column(name = "email_")
  private String email;

  @Column(name = "phone_")
  private String phone;

  @Column(name = "phone_area_code")
  private String phoneAreaCode;

  @Column(name = "phone_verified")
  private Boolean phoneVerified;

  @Column(name = "avatar_")
  private String avatar;

  @Column(name = "status_")
  private UserStatus status;

  @Column(name = "email_verified")
  private Boolean emailVerified;

  @Column(name = "auth_total")
  private Long authTotal;

  @Column(name = "last_auth_ip")
  private String lastAuthIp;

  @Column(name = "last_auth_time")
  private LocalDateTime lastAuthTime;

  @Column(name = "last_update_password_time")
  private LocalDateTime lastUpdatePasswordTime;

  @Column(name = "expand_")
  private String expand;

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
            this.getId(),
            this.getUsername(),
            this.getPassword(),
            UserType.ADMIN,
            !isDisabled(),
            true,
            true,
            !isLocked(),
            authorities);
    userDetails.setAvatar(this.getAvatar());
    userDetails.setPhone(this.getPhone());
    userDetails.setPhoneAreaCode(this.getPhoneAreaCode());
    userDetails.setPhoneVerified(this.getPhoneVerified());
    userDetails.setEmail(this.getEmail());
    userDetails.setEmailVerified(this.getEmailVerified());
    userDetails.setLastUpdatePasswordTime(this.getLastUpdatePasswordTime());
    userDetails.setFullName(this.getFullName());
    userDetails.setUpdateTime(this.getUpdateTime());
    userDetails.setNeedChangePassword(this.getNeedChangePassword());

    return userDetails;
  }
}
