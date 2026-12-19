package cn.tolim.brainid.auth.service;

import static cn.tolim.brainid.support.constant.BrainIdConstants.FORGET_PASSWORD_TOKEN_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.auth.oidc.BackChannelLogoutSender;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserHistoryPasswordEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.exception.OtpSendException;
import cn.tolim.brainid.communal.exception.OtpSendTooFrequentlyException;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.support.exception.BadParamsException;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@SuppressWarnings("unchecked")
class PasswordResetServiceTest {

  private static final String OLD_PASSWORD = "old-password";
  private static final String NEW_PASSWORD = "new-password";
  private static final String OLD_HASH = "old-hash";
  private static final String NEW_HASH = "new-hash";

  private UserRepository userRepository;
  private OtpContextHelp otpContextHelp;
  private StringRedisTemplate stringRedisTemplate;
  private ValueOperations<String, String> valueOperations;
  private PasswordEncoder passwordEncoder;
  private PasswordPolicyManager passwordPolicyManager;
  private SessionRegistry sessionRegistry;
  private UserHistoryPasswordRepository userHistoryPasswordRepository;
  private BackChannelLogoutSender backChannelLogoutSender;
  private PasswordResetService passwordResetService;

  @BeforeEach
  void setUp() {
    userRepository = mock(UserRepository.class);
    otpContextHelp = mock(OtpContextHelp.class);
    stringRedisTemplate = mock(StringRedisTemplate.class);
    valueOperations = mock(ValueOperations.class);
    passwordEncoder = mock(PasswordEncoder.class);
    passwordPolicyManager = mock(PasswordPolicyManager.class);
    sessionRegistry = mock(SessionRegistry.class);
    userHistoryPasswordRepository = mock(UserHistoryPasswordRepository.class);
    backChannelLogoutSender = mock(BackChannelLogoutSender.class);
    when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
    passwordResetService =
        new PasswordResetService(
            userRepository,
            otpContextHelp,
            stringRedisTemplate,
            passwordEncoder,
            passwordPolicyManager,
            sessionRegistry,
            userHistoryPasswordRepository,
            backChannelLogoutSender);
  }

  @AfterEach
  void tearDown() {
    RequestContextHolder.resetRequestAttributes();
    SecurityContextHolder.clearContext();
  }

  @Test
  void returnsSuccessForUnknownEmailWithoutRevealingExistence() {
    when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

    Boolean result = passwordResetService.forgetPasswordCode("unknown@example.com");

    assertThat(result).isTrue();
    verify(otpContextHelp, never()).sendOtp(anyString(), anyString(), any());
  }

  @Test
  void returnsTheSameSuccessWhenEmailOtpSendIsThrottled() {
    when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(new UserEntity()));
    when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());
    doThrow(new OtpSendTooFrequentlyException("too frequent"))
        .when(otpContextHelp)
        .sendOtp(eq("user@example.com"), eq(MailType.FORGET_PASSWORD.getCode()), eq(MessageNoticeChannel.MAIL));

    assertThat(passwordResetService.forgetPasswordCode("user@example.com")).isTrue();
    assertThat(passwordResetService.forgetPasswordCode("user@example.com")).isTrue();
    assertThat(passwordResetService.forgetPasswordCode("unknown@example.com")).isTrue();
    assertThat(passwordResetService.forgetPasswordCode("unknown@example.com")).isTrue();
  }

  @Test
  void returnsTheSameSuccessWhenPhoneOtpSendIsThrottled() {
    when(userRepository.findByPhone("13800138000")).thenReturn(Optional.of(new UserEntity()));
    when(userRepository.findByEmail("13800138000")).thenReturn(Optional.empty());
    doThrow(new OtpSendTooFrequentlyException("too frequent"))
        .when(otpContextHelp)
        .sendOtp(
            eq("13800138000"), eq(SmsType.FORGET_PASSWORD.getCode()), eq(MessageNoticeChannel.SMS));

    assertThat(passwordResetService.forgetPasswordCode("13800138000")).isTrue();
    assertThat(passwordResetService.forgetPasswordCode("13800138000")).isTrue();
    assertThat(passwordResetService.forgetPasswordCode("13800139000")).isTrue();
  }

  @Test
  void propagatesResetOtpSendFailuresOtherThanThrottling() {
    when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(new UserEntity()));
    doThrow(new OtpSendException("smtp down"))
        .when(otpContextHelp)
        .sendOtp(
            eq("user@example.com"),
            eq(MailType.FORGET_PASSWORD.getCode()),
            eq(MessageNoticeChannel.MAIL));

    assertThatThrownBy(() -> passwordResetService.forgetPasswordCode("user@example.com"))
        .isInstanceOf(OtpSendException.class);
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

  @Test
  void forgotPasswordRejectsPasswordThatViolatesPolicy() {
    UserEntity user = forgetPasswordUser();
    when(passwordEncoder.matches(NEW_PASSWORD, OLD_HASH)).thenReturn(false);
    doThrow(new PasswordInvalidException("weak password"))
        .when(passwordPolicyManager)
        .validate(user, NEW_PASSWORD);

    assertThatThrownBy(() -> passwordResetService.forgetPassword(NEW_PASSWORD))
        .isInstanceOf(PasswordInvalidException.class);

    verify(userRepository, never()).save(user);
    verifyNoInteractions(userHistoryPasswordRepository);
  }

  @Test
  void forgotPasswordRejectsCurrentPasswordReuse() {
    UserEntity user = forgetPasswordUser();
    when(passwordEncoder.matches(NEW_PASSWORD, OLD_HASH)).thenReturn(true);

    assertThatThrownBy(() -> passwordResetService.forgetPassword(NEW_PASSWORD))
        .isInstanceOf(PasswordInvalidException.class);

    verifyNoInteractions(passwordPolicyManager, userHistoryPasswordRepository);
    verify(userRepository, never()).save(user);
  }

  @Test
  void forgotPasswordRecordsHistoryAndClearsForcedPasswordChange() {
    UserEntity user = forgetPasswordUser();
    when(passwordEncoder.matches(NEW_PASSWORD, OLD_HASH)).thenReturn(false);
    when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn(NEW_HASH);

    assertThat(passwordResetService.forgetPassword(NEW_PASSWORD)).isTrue();

    verify(passwordPolicyManager).validate(user, NEW_PASSWORD);
    verify(userRepository).save(user);
    assertThat(user.getPassword()).isEqualTo(NEW_HASH);
    assertThat(user.getNeedChangePassword()).isFalse();
    ArgumentCaptor<UserHistoryPasswordEntity> history =
        ArgumentCaptor.forClass(UserHistoryPasswordEntity.class);
    verify(userHistoryPasswordRepository).save(history.capture());
    assertThat(history.getValue().getUserId()).isEqualTo("user-1");
    assertThat(history.getValue().getPassword()).isEqualTo(NEW_HASH);
    assertThat(history.getValue().getChangeTime()).isNotNull();
  }

  @Test
  void authenticatedResetRevokesEveryOidcAuthorizationButKeepsTheCurrentHttpSession() {
    UserEntity user = user();
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(OLD_PASSWORD, OLD_HASH)).thenReturn(true);
    when(passwordEncoder.matches(NEW_PASSWORD, OLD_HASH)).thenReturn(false);
    when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn(NEW_HASH);

    UserDetails principal =
        new UserDetails(
            "user-1",
            "alice",
            OLD_HASH,
            UserType.USER,
            true,
            true,
            true,
            true,
            List.of());
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));
    HttpSession session = mock(HttpSession.class);
    when(session.getId()).thenReturn("current-session");
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getSession(false)).thenReturn(session);
    SessionInformation current =
        new SessionInformation(principal, "current-session", Date.from(Instant.now()));
    SessionInformation other =
        new SessionInformation(principal, "other-session", Date.from(Instant.now()));
    when(sessionRegistry.getAllSessions("alice", false)).thenReturn(List.of(current, other));

    assertThat(
            passwordResetService.resetPassword(
                OLD_PASSWORD, NEW_PASSWORD, request, mock(HttpServletResponse.class)))
        .isTrue();

    verify(backChannelLogoutSender).sendLogoutTokens("current-session");
    verify(backChannelLogoutSender).sendLogoutTokens("other-session");
    assertThat(current.isExpired()).isFalse();
    assertThat(other.isExpired()).isTrue();
    verify(userHistoryPasswordRepository).save(any(UserHistoryPasswordEntity.class));
  }

  private UserEntity forgetPasswordUser() {
    HttpSession session = mock(HttpSession.class);
    when(session.getId()).thenReturn("session-1");
    when(session.getAttribute(FORGET_PASSWORD_TOKEN_ID)).thenReturn("token-id");
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getSession()).thenReturn(session);
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    when(valueOperations.get("session-1token-id")).thenReturn("user-1");

    UserEntity user = user();
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    when(sessionRegistry.getAllSessions("alice", false)).thenReturn(List.of());
    return user;
  }

  private static UserEntity user() {
    UserEntity user = new UserEntity();
    user.setId("user-1");
    user.setUsername("alice");
    user.setPassword(OLD_HASH);
    user.setNeedChangePassword(true);
    return user;
  }
}
