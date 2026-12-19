package cn.tolim.brainid.portal.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserHistoryPasswordEntity;
import cn.tolim.brainid.communal.entity.account.UserIdpBindEntity;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserIdpRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import cn.tolim.brainid.portal.converter.AccountConverter;
import cn.tolim.brainid.portal.pojo.request.ChangePhoneRequest;
import cn.tolim.brainid.portal.pojo.request.ChangePasswordRequest;
import cn.tolim.brainid.portal.pojo.request.ResetPasswordRequest;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;

class AccountServiceImplTest {

  private final AccountConverter accountConverter = mock(AccountConverter.class);
  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final UserDetailRepository userDetailRepository = mock(UserDetailRepository.class);
  private final UserHistoryPasswordRepository userHistoryPasswordRepository =
      mock(UserHistoryPasswordRepository.class);
  private final SessionRegistry sessionRegistry = mock(SessionRegistry.class);
  private final SsoSessionManager ssoSessionManager = mock(SsoSessionManager.class);
  private final OtpContextHelp otpContextHelp = mock(OtpContextHelp.class);
  private final SmsMsgEventPublish smsMsgEventPublish = mock(SmsMsgEventPublish.class);
  private final PasswordPolicyManager passwordPolicyManager = mock(PasswordPolicyManager.class);
  private final IdentityProviderRepository identityProviderRepository =
      mock(IdentityProviderRepository.class);
  private final UserIdpRepository userIdpRepository = mock(UserIdpRepository.class);

  private final AccountServiceImpl service = createService();

  @BeforeEach
  void authenticate() {
    authenticate("user-1");
    when(sessionRegistry.getAllSessions("alice", false)).thenReturn(List.of());
  }

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void unbindsOnlyCurrentUsersIdentityProviderBinding() {
    UserIdpBindEntity binding = new UserIdpBindEntity();
    binding.setId("bind-1");
    binding.setUserId("user-1");
    when(userIdpRepository.findByIdAndUserId("bind-1", "user-1"))
        .thenReturn(Optional.of(binding));

    assertThat(service.unbindIdp("bind-1")).isTrue();

    verify(userIdpRepository).delete(binding);
  }

  @Test
  void refusesToUnbindAnotherUsersIdentityProviderBinding() {
    when(userIdpRepository.findByIdAndUserId("bind-1", "user-1"))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.unbindIdp("bind-1"))
        .isInstanceOf(BrainIdException.class);
    verify(userIdpRepository, never()).delete(any(UserIdpBindEntity.class));
  }

  @Test
  void passwordChangeRecordsPasswordHistory() {
    UserEntity user = user();
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    when(otpContextHelp.checkOtp(anyString(), any(), anyString(), anyString())).thenReturn(true);
    when(passwordEncoder.matches("new-password", "old-encoded")).thenReturn(false);
    when(passwordEncoder.encode("new-password")).thenReturn("encoded-password");
    ChangePasswordRequest request = new ChangePasswordRequest();
    request.setChannel(MessageNoticeChannel.SMS);
    request.setVerifyCode("123456");
    request.setNewPassword("new-password");

    assertThat(service.changePassword(request)).isTrue();

    ArgumentCaptor<UserHistoryPasswordEntity> captor =
        ArgumentCaptor.forClass(UserHistoryPasswordEntity.class);
    verify(userHistoryPasswordRepository).save(captor.capture());
    assertThat(captor.getValue().getUserId()).isEqualTo("user-1");
    assertThat(captor.getValue().getPassword()).isEqualTo("encoded-password");
    assertThat(captor.getValue().getChangeTime()).isNotNull();
    assertThat(user.getNeedChangePassword()).isFalse();
    verify(ssoSessionManager).terminateUserSessions("alice");
  }

  @Test
  void passwordChangeRejectsCurrentPassword() {
    UserEntity user = user();
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    when(otpContextHelp.checkOtp(anyString(), any(), anyString(), anyString())).thenReturn(true);
    when(passwordEncoder.matches("old-encoded", "old-encoded")).thenReturn(true);
    ChangePasswordRequest request = new ChangePasswordRequest();
    request.setChannel(MessageNoticeChannel.SMS);
    request.setVerifyCode("123456");
    request.setNewPassword("old-encoded");

    assertThatThrownBy(() -> service.changePassword(request))
        .hasMessage(Messages.get("error.portal.password.same_as_current"));
    verify(userHistoryPasswordRepository, never()).save(any(UserHistoryPasswordEntity.class));
  }

  @Test
  void passwordResetRecordsPasswordHistory() {
    UserEntity user = user();
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("old-password", "old-encoded")).thenReturn(true);
    when(passwordEncoder.matches("new-password", "old-encoded")).thenReturn(false);
    when(passwordEncoder.encode("new-password")).thenReturn("encoded-password");
    ResetPasswordRequest request = new ResetPasswordRequest();
    request.setOldPassword("old-password");
    request.setNewPassword("new-password");

    assertThat(service.resetPassword(request)).isTrue();

    ArgumentCaptor<UserHistoryPasswordEntity> captor =
        ArgumentCaptor.forClass(UserHistoryPasswordEntity.class);
    verify(userHistoryPasswordRepository).save(captor.capture());
    assertThat(captor.getValue().getUserId()).isEqualTo("user-1");
    assertThat(captor.getValue().getPassword()).isEqualTo("encoded-password");
  }

  @Test
  void phoneChangeStoresNormalizedPhoneAndAreaCode() {
    UserEntity user = user();
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    when(otpContextHelp.checkOtp(anyString(), any(), anyString(), anyString())).thenReturn(true);
    when(userRepository.findByPhone("13900000000")).thenReturn(Optional.empty());
    ChangePhoneRequest request = new ChangePhoneRequest();
    request.setPhone("+8613900000000");
    request.setOtp("123456");

    assertThat(service.changePhone(request)).isTrue();

    verify(otpContextHelp)
        .checkOtp(
            SmsType.UPDATE_PHONE.getCode(),
            MessageNoticeChannel.SMS,
            "+8613900000000",
            "123456");
    verify(userRepository).updateByIdAndPhone("user-1", "13900000000", "86");
  }

  @Test
  void phoneChangeRejectsNormalizedPhoneOwnedByAnotherUser() {
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user()));
    when(otpContextHelp.checkOtp(anyString(), any(), anyString(), anyString())).thenReturn(true);
    UserEntity other = user();
    other.setId("user-2");
    when(userRepository.findByPhone("13900000000")).thenReturn(Optional.of(other));
    ChangePhoneRequest request = new ChangePhoneRequest();
    request.setPhone("+8613900000000");
    request.setOtp("123456");

    assertThatThrownBy(() -> service.changePhone(request))
        .hasMessage(Messages.get("error.portal.account.phone_in_use", "+8613900000000"));
    verify(userRepository, never()).updateByIdAndPhone(anyString(), anyString(), anyString());
  }

  private AccountServiceImpl createService() {
    AsyncConfigurer asyncConfigurer = mock(AsyncConfigurer.class);
    when(asyncConfigurer.getAsyncExecutor()).thenReturn(Runnable::run);
    return new AccountServiceImpl(
        asyncConfigurer,
        accountConverter,
        passwordEncoder,
        userRepository,
        userDetailRepository,
        userHistoryPasswordRepository,
        sessionRegistry,
        ssoSessionManager,
        otpContextHelp,
        smsMsgEventPublish,
        passwordPolicyManager,
        identityProviderRepository,
        userIdpRepository);
  }

  private static UserEntity user() {
    UserEntity user = new UserEntity();
    user.setId("user-1");
    user.setUsername("alice");
    user.setPhone("13800000000");
    user.setEmail("alice@example.com");
    user.setPassword("old-encoded");
    return user;
  }

  private static void authenticate(String userId) {
    UserDetails principal =
        new UserDetails(
            userId,
            "alice",
            "",
            UserType.USER,
            true,
            true,
            true,
            true,
            List.of());
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
  }
}
