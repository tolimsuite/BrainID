package cn.tolim.brainid.mgt.service.account.userdetail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.mgt.service.setting.AdministratorService;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

class UserDetailsServiceImplTest {

  private final AdministratorService administratorService = mock(AdministratorService.class);

  private final UserDetailsServiceImpl service =
      new UserDetailsServiceImpl(administratorService);

  @Test
  void loadsAdministratorIdentities() {
    UserEntity admin = administrator();
    UserDetails details = mock(UserDetails.class);
    when(administratorService.findByUsernameOrPhoneOrEmail("ops"))
        .thenReturn(Optional.of(admin));
    when(administratorService.getUserDetails(admin)).thenReturn(details);

    assertThat(service.loadUserByUsername("ops")).isSameAs(details);
  }

  @Test
  void rejectsUserIdentities() {
    UserEntity user = administrator();
    user.setUserType(UserType.USER);
    when(administratorService.findByUsernameOrPhoneOrEmail("alice"))
        .thenReturn(Optional.of(user));

    assertThatThrownBy(() -> service.loadUserByUsername("alice"))
        .isInstanceOf(UsernameNotFoundException.class);
    verify(administratorService, never()).getUserDetails(any(UserEntity.class));
  }

  @Test
  void rejectsUnknownIdentities() {
    when(administratorService.findByUsernameOrPhoneOrEmail("ghost"))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.loadUserByUsername("ghost"))
        .isInstanceOf(UsernameNotFoundException.class);
  }

  private UserEntity administrator() {
    UserEntity admin = new UserEntity();
    admin.setId("account-1");
    admin.setUsername("ops");
    admin.setUserType(UserType.ADMIN);
    admin.setStatus(UserStatus.ENABLED);
    return admin;
  }
}
