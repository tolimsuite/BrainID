package cn.tolim.brainid.mgt.service.setting;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_ADMIN_USERNAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserHistoryPasswordEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.mgt.converter.setting.AdministratorConverter;
import cn.tolim.brainid.mgt.service.setting.impl.AdministratorServiceImpl;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;

class AdministratorServiceImplTest {

  private final UserRepository userRepository = mock(UserRepository.class);

  private final SessionRegistry sessionRegistry = mock(SessionRegistry.class);

  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

  private final PasswordPolicyManager passwordPolicyManager = mock(PasswordPolicyManager.class);

  private final UserHistoryPasswordRepository userHistoryPasswordRepository =
      mock(UserHistoryPasswordRepository.class);

  private final AdministratorServiceImpl service = createService();

  private AdministratorServiceImpl createService() {
    AsyncConfigurer asyncConfigurer = mock(AsyncConfigurer.class);
    when(asyncConfigurer.getAsyncExecutor()).thenReturn(Runnable::run);
    return new AdministratorServiceImpl(
        userRepository,
        mock(AdministratorConverter.class),
        passwordEncoder,
        sessionRegistry,
        asyncConfigurer,
        userHistoryPasswordRepository,
        passwordPolicyManager);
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

  @Test
  void resetPasswordValidatesPolicyAndRecordsHistory() {
    UserEntity admin = administrator("ops");
    String newPassword = "New-Password-123";
    when(userRepository.findById("account-1")).thenReturn(Optional.of(admin));
    when(passwordEncoder.matches(newPassword, "old-hash")).thenReturn(false);
    when(passwordEncoder.encode(newPassword)).thenReturn("new-hash");
    when(sessionRegistry.getAllSessions(anyString(), any(Boolean.class))).thenReturn(List.of());

    assertThat(service.resetAdministratorPassword("account-1", encoded(newPassword))).isTrue();

    verify(passwordPolicyManager).validate(admin, newPassword);
    verify(userRepository).save(admin);
    assertThat(admin.getPassword()).isEqualTo("new-hash");
    assertThat(admin.getNeedChangePassword()).isFalse();
    ArgumentCaptor<UserHistoryPasswordEntity> history =
        ArgumentCaptor.forClass(UserHistoryPasswordEntity.class);
    verify(userHistoryPasswordRepository).save(history.capture());
    assertThat(history.getValue().getUserId()).isEqualTo("account-1");
    assertThat(history.getValue().getPassword()).isEqualTo("new-hash");
    assertThat(history.getValue().getChangeTime()).isNotNull();
  }

  @Test
  void resetPasswordRejectsCurrentPasswordReuse() {
    UserEntity admin = administrator("ops");
    String newPassword = "New-Password-123";
    when(userRepository.findById("account-1")).thenReturn(Optional.of(admin));
    when(passwordEncoder.matches(newPassword, "old-hash")).thenReturn(true);

    assertThatThrownBy(
            () -> service.resetAdministratorPassword("account-1", encoded(newPassword)))
        .isInstanceOf(PasswordInvalidException.class);

    verifyNoInteractions(passwordPolicyManager, userHistoryPasswordRepository);
    verify(userRepository, never()).save(admin);
  }

  @Test
  void resetPasswordRejectsPasswordThatViolatesPolicy() {
    UserEntity admin = administrator("ops");
    String newPassword = "weak-password";
    when(userRepository.findById("account-1")).thenReturn(Optional.of(admin));
    when(passwordEncoder.matches(newPassword, "old-hash")).thenReturn(false);
    doThrow(new PasswordInvalidException("weak password"))
        .when(passwordPolicyManager)
        .validate(admin, newPassword);

    assertThatThrownBy(
            () -> service.resetAdministratorPassword("account-1", encoded(newPassword)))
        .isInstanceOf(PasswordInvalidException.class);

    verify(userRepository, never()).save(admin);
    verifyNoInteractions(userHistoryPasswordRepository);
  }

  private UserEntity administrator(String username) {
    UserEntity admin = new UserEntity();
    admin.setId("account-1");
    admin.setUsername(username);
    admin.setPassword("old-hash");
    admin.setUserType(UserType.ADMIN);
    admin.setStatus(UserStatus.ENABLED);
    return admin;
  }

  private static String encoded(String password) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(password.getBytes(StandardCharsets.UTF_8));
  }
}
