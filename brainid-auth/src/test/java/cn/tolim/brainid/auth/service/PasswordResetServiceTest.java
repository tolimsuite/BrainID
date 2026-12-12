package cn.tolim.brainid.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.support.exception.BadParamsException;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;

class PasswordResetServiceTest {

  private UserRepository userRepository;
  private OtpContextHelp otpContextHelp;
  private PasswordResetService passwordResetService;

  @BeforeEach
  void setUp() {
    userRepository = mock(UserRepository.class);
    otpContextHelp = mock(OtpContextHelp.class);
    passwordResetService =
        new PasswordResetService(
            userRepository,
            otpContextHelp,
            mock(StringRedisTemplate.class),
            mock(PasswordEncoder.class),
            mock(PasswordPolicyManager.class),
            mock(SessionRegistry.class));
  }

  @Test
  void returnsSuccessForUnknownEmailWithoutRevealingExistence() {
    when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

    Boolean result = passwordResetService.forgetPasswordCode("unknown@example.com");

    assertThat(result).isTrue();
    verify(otpContextHelp, never()).sendOtp(anyString(), anyString(), any());
  }

  @Test
  void sendsOtpForKnownEmail() {
    when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(new UserEntity()));

    Boolean result = passwordResetService.forgetPasswordCode("user@example.com");

    assertThat(result).isTrue();
    verify(otpContextHelp)
        .sendOtp(
            eq("user@example.com"),
            eq(MailType.FORGET_PASSWORD.getCode()),
            eq(MessageNoticeChannel.MAIL));
  }

  @Test
  void returnsSuccessForUnknownPhoneWithoutRevealingExistence() {
    when(userRepository.findByPhone(anyString())).thenReturn(Optional.empty());

    Boolean result = passwordResetService.forgetPasswordCode("13800138000");

    assertThat(result).isTrue();
    verify(otpContextHelp, never()).sendOtp(anyString(), anyString(), any());
  }

  @Test
  void sendsOtpForKnownPhone() {
    when(userRepository.findByPhone(anyString())).thenReturn(Optional.of(new UserEntity()));

    Boolean result = passwordResetService.forgetPasswordCode("13800138000");

    assertThat(result).isTrue();
    verify(otpContextHelp)
        .sendOtp(
            anyString(),
            eq(SmsType.FORGET_PASSWORD.getCode()),
            eq(MessageNoticeChannel.SMS));
  }

  @Test
  void rejectsRecipientThatIsNeitherEmailNorPhone() {
    assertThatThrownBy(() -> passwordResetService.forgetPasswordCode("not-a-recipient"))
        .isInstanceOf(BadParamsException.class);

    verifyNoInteractions(userRepository);
    verifyNoInteractions(otpContextHelp);
  }
}
