package cn.tolim.brainid.support.security.userdetails;

import java.io.Serial;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import lombok.Getter;
import lombok.Setter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

@Getter
@Setter
public class UserDetails extends User {

  @Serial private static final long serialVersionUID = 8227098865368453321L;

  private final String id;
  private UserType userType;
  private String email;
  private String phone;
  private String phoneAreaCode;
  private String fullName;
  private String nickName;
  private String avatar;
  private String employeeNumber;
  private String externalId;
  private Boolean emailVerified;
  private Boolean phoneVerified;
  private Boolean needChangePassword;
  private LocalDate expireDate;
  private LocalDateTime lastUpdatePasswordTime;
  private LocalDateTime updateTime;
  private Collection<Application> applications = List.of();

  public UserDetails(
      String id,
      String username,
      String password,
      UserType userType,
      boolean enabled,
      boolean accountNonExpired,
      boolean credentialsNonExpired,
      boolean accountNonLocked,
      Collection<? extends GrantedAuthority> authorities) {
    super(
        username,
        password == null ? "" : password,
        enabled,
        accountNonExpired,
        credentialsNonExpired,
        accountNonLocked,
        authorities);
    this.id = id;
    this.userType = userType;
  }

  public void setApplications(Collection<Application> applications) {
    this.applications = List.copyOf(Objects.requireNonNull(applications, "applications"));
  }
}
