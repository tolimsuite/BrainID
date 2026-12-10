package cn.tolim.brainid.mgt.service.setting;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_ADMIN_USERNAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.mgt.converter.setting.AdministratorConverter;
import cn.tolim.brainid.mgt.service.setting.impl.AdministratorServiceImpl;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import java.util.Optional;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;

class AdministratorServiceImplTest {

  private final UserRepository userRepository = mock(UserRepository.class);

  private final SessionRegistry sessionRegistry = mock(SessionRegistry.class);

  private final AdministratorServiceImpl service = createService();

  private AdministratorServiceImpl createService() {
    AsyncConfigurer asyncConfigurer = mock(AsyncConfigurer.class);
    when(asyncConfigurer.getAsyncExecutor()).thenReturn(Runnable::run);
    return new AdministratorServiceImpl(
        userRepository,
        mock(AdministratorConverter.class),
        mock(PasswordEncoder.class),
        sessionRegistry,
        asyncConfigurer);
  }

  @Test
  void deletingAnAdministratorDemotesTheAccount() {
    UserEntity admin = administrator("ops");
    when(userRepository.findById("account-2")).thenReturn(Optional.of(admin));
    when(sessionRegistry.getAllSessions(anyString(), any(Boolean.class))).thenReturn(List.of());

    assertThat(service.deleteAdministrator("account-2")).isTrue();

    assertThat(admin.getUserType()).isEqualTo(UserType.USER);
    verify(userRepository).save(admin);
  }

  @Test
  void refusesToDeleteTheDefaultAdministrator() {
    UserEntity admin = administrator(DEFAULT_ADMIN_USERNAME);
    when(userRepository.findById("account-1")).thenReturn(Optional.of(admin));

    assertThatThrownBy(() -> service.deleteAdministrator("account-1"))
        .isInstanceOf(BrainIdException.class);
    verify(userRepository, never()).save(admin);
  }

  @Test
  void refusesToModifyNonAdministratorAccounts() {
    UserEntity user = administrator("alice");
    user.setUserType(UserType.USER);
    when(userRepository.findById("account-3")).thenReturn(Optional.of(user));

    assertThatThrownBy(() -> service.deleteAdministrator("account-3"))
        .isInstanceOf(BrainIdException.class);
    assertThat(user.getUserType()).isEqualTo(UserType.USER);
  }

  @Test
  void grantsTheAccountTypeAsAuthority() {
    UserEntity user = administrator("alice");
    user.setUserType(UserType.USER);

    UserDetails details = service.getUserDetails(user);

    assertThat(details.getUserType()).isEqualTo(UserType.USER);
    assertThat(details.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactly("user");
  }

  private UserEntity administrator(String username) {
    UserEntity admin = new UserEntity();
    admin.setId("account-1");
    admin.setUsername(username);
    admin.setUserType(UserType.ADMIN);
    admin.setStatus(UserStatus.ENABLED);
    return admin;
  }
}
