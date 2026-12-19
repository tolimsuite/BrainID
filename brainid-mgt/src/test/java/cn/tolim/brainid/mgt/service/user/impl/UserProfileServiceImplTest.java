package cn.tolim.brainid.mgt.service.user.impl;

import static cn.tolim.brainid.support.constant.BrainIdConstants.FORGET_PASSWORD_TOKEN_ID;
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
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.mgt.converter.user.UserProfileConverter;
import cn.tolim.brainid.mgt.pojo.update.user.ChangePhoneRequest;
import cn.tolim.brainid.mgt.pojo.update.user.ChangePasswordRequest;
import cn.tolim.brainid.mgt.pojo.update.user.ForgetPasswordRequest;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@SuppressWarnings("unchecked")
class UserProfileServiceImplTest {

  private static final String OLD_PASSWORD = "old-password";
  private static final String NEW_PASSWORD = "new-password";
  private static final String OLD_HASH = "old-hash";
  private static final String NEW_HASH = "new-hash";

  private UserRepository userRepository;
  private StringRedisTemplate stringRedisTemplate;
  private ValueOperations<String, String> valueOperations;
  private PasswordEncoder passwordEncoder;
  private PasswordPolicyManager passwordPolicyManager;
  private SessionRegistry sessionRegistry;
  private UserHistoryPasswordRepository userHistoryPasswordRepository;
  private OtpContextHelp otpContextHelp;
  private SmsMsgEventPublish smsMsgEventPublish;
  private UserProfileServiceImpl service;

  @BeforeEach
  void setUp() {
    userRepository = mock(UserRepository.class);
    stringRedisTemplate = mock(StringRedisTemplate.class);
    valueOperations = mock(ValueOperations.class);
    passwordEncoder = mock(PasswordEncoder.class);
    passwordPolicyManager = mock(PasswordPolicyManager.class);
    sessionRegistry = mock(SessionRegistry.class);
    userHistoryPasswordRepository = mock(UserHistoryPasswordRepository.class);
    otpContextHelp = mock(OtpContextHelp.class);
    smsMsgEventPublish = mock(SmsMsgEventPublish.class);
    when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);

    AsyncConfigurer asyncConfigurer = mock(AsyncConfigurer.class);
    when(asyncConfigurer.getAsyncExecutor()).thenReturn(Runnable::run);
    service =
        new UserProfileServiceImpl(
            asyncConfigurer,
            mock(UserProfileConverter.class),
            passwordEncoder,
            passwordPolicyManager,
            userRepository,
            sessionRegistry,
            otpContextHelp,
            smsMsgEventPublish,
            stringRedisTemplate,
            userHistoryPasswordRepository);
  }

  @AfterEach
  void tearDown() {
    RequestContextHolder.resetRequestAttributes();
    SecurityContextHolder.clearContext();
  }

  @Test
  void forgotPasswordRejectsPasswordThatViolatesPolicy() {
    UserEntity user = forgetPasswordUser();
    when(passwordEncoder.matches(NEW_PASSWORD, OLD_HASH)).thenReturn(false);
    doThrow(new PasswordInvalidException("weak password"))
        .when(passwordPolicyManager)
        .validate(user, NEW_PASSWORD);

    assertThatThrownBy(
            () -> service.forgetPassword(forgetPasswordRequest(NEW_PASSWORD)))
        .isInstanceOf(PasswordInvalidException.class);

    verify(userRepository, never()).save(user);
    verifyNoInteractions(userHistoryPasswordRepository);
  }

  @Test
  void forgotPasswordRejectsCurrentPasswordReuse() {
    UserEntity user = forgetPasswordUser();
    when(passwordEncoder.matches(NEW_PASSWORD, OLD_HASH)).thenReturn(true);

    assertThatThrownBy(
            () -> service.forgetPassword(forgetPasswordRequest(NEW_PASSWORD)))
        .isInstanceOf(PasswordInvalidException.class);

    verifyNoInteractions(passwordPolicyManager, userHistoryPasswordRepository);
    verify(userRepository, never()).save(user);
  }

  @Test
  void forgotPasswordRecordsHistoryAndClearsForcedPasswordChange() {
    UserEntity user = forgetPasswordUser();
    when(passwordEncoder.matches(NEW_PASSWORD, OLD_HASH)).thenReturn(false);
    when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn(NEW_HASH);

    assertThat(service.forgetPassword(forgetPasswordRequest(NEW_PASSWORD))).isTrue();

    verify(passwordPolicyManager).validate(user, NEW_PASSWORD);
    verify(userRepository).save(user);
    assertThat(user.getPassword()).isEqualTo(NEW_HASH);
    assertThat(user.getNeedChangePassword()).isFalse();
    assertHistorySaved();
  }

  @Test
  void authenticatedPasswordChangeRecordsHistory() {
    UserEntity user = user();
    UserDetails principal =
        new UserDetails(
            "user-1",
            "alice",
            OLD_HASH,
            UserType.ADMIN,
            true,
            true,
            true,
            true,
            List.of());
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(OLD_PASSWORD, OLD_HASH)).thenReturn(true);
    when(passwordEncoder.matches(NEW_PASSWORD, OLD_HASH)).thenReturn(false);
    when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn(NEW_HASH);
    when(sessionRegistry.getAllSessions("alice", false)).thenReturn(List.of());
    ChangePasswordRequest request = new ChangePasswordRequest();
    request.setOldPassword(OLD_PASSWORD);
    request.setNewPassword(NEW_PASSWORD);

    assertThat(service.changePassword(request)).isTrue();

    verify(passwordPolicyManager).validate(user, NEW_PASSWORD);
    verify(userRepository).save(user);
    assertThat(user.getNeedChangePassword()).isFalse();
    assertHistorySaved();
  }

  @Test
  void changePhoneNormalizesTheStoredNumberAndAreaCode() {
    UserEntity user = user();
    authenticate();
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    when(otpContextHelp.checkOtp(any(), any(), anyString(), anyString())).thenReturn(true);
    when(userRepository.findByPhone("13900000000")).thenReturn(Optional.empty());
    ChangePhoneRequest request = new ChangePhoneRequest();
    request.setPhone("+8613900000000");
    request.setOtp("123456");

    assertThat(service.changePhone(request)).isTrue();

    verify(otpContextHelp).checkOtp(any(), any(), anyString(), anyString());
    verify(userRepository).findByPhone("13900000000");
    verify(userRepository).updateByIdAndPhone("user-1", "13900000000", "86");
  }

  @Test
  void changePhoneRejectsANormalizedNumberBoundToAnotherUser() {
    UserEntity user = user();
    authenticate();
    UserEntity other = new UserEntity();
    other.setId("other-user");
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    when(otpContextHelp.checkOtp(any(), any(), anyString(), anyString())).thenReturn(true);
    when(userRepository.findByPhone("13900000000")).thenReturn(Optional.of(other));
    ChangePhoneRequest request = new ChangePhoneRequest();
    request.setPhone("+8613900000000");
    request.setOtp("123456");

    assertThatThrownBy(() -> service.changePhone(request)).isInstanceOf(BrainIdException.class);

    verify(userRepository, never()).updateByIdAndPhone(anyString(), anyString(), anyString());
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

  private void assertHistorySaved() {
    ArgumentCaptor<UserHistoryPasswordEntity> history =
        ArgumentCaptor.forClass(UserHistoryPasswordEntity.class);
    verify(userHistoryPasswordRepository).save(history.capture());
    assertThat(history.getValue().getUserId()).isEqualTo("user-1");
    assertThat(history.getValue().getPassword()).isEqualTo(NEW_HASH);
    assertThat(history.getValue().getChangeTime()).isNotNull();
  }

  private static ForgetPasswordRequest forgetPasswordRequest(String password) {
    ForgetPasswordRequest request = new ForgetPasswordRequest();
    request.setNewPassword(password);
    return request;
  }

  private static UserEntity user() {
    UserEntity user = new UserEntity();
    user.setId("user-1");
    user.setUsername("alice");
    user.setPassword(OLD_HASH);
    user.setUserType(UserType.ADMIN);
    user.setStatus(UserStatus.ENABLED);
    user.setNeedChangePassword(true);
    return user;
  }

  private static void authenticate() {
    UserDetails principal =
        new UserDetails(
            "user-1",
            "alice",
            OLD_HASH,
            UserType.ADMIN,
            true,
            true,
            true,
            true,
            List.of());
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));
  }
}
