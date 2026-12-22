package cn.tolim.brainid.auth.mfa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.authentication.core.authentication.OtpAuthentication;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptContextHelp;
import cn.tolim.brainid.communal.entity.authn.UserMfaCredentialEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.authn.UserMfaCredentialRepository;
import cn.tolim.brainid.core.security.mfa.MfaConfigurationService;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;

class MfaChallengeServiceTest {

  private final MfaConfigurationService mfaConfigurationService =
      mock(MfaConfigurationService.class);
  private final OtpContextHelp otpContextHelp = mock(OtpContextHelp.class);
  private final TotpService totpService = mock(TotpService.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final UserMfaCredentialRepository credentialRepository =
      mock(UserMfaCredentialRepository.class);
  private final UserDetailsService userDetailsService = mock(UserDetailsService.class);
  private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
  private final ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
  private final CacheProperties cacheProperties = new CacheProperties();

  private final MfaChallengeService service =
      new MfaChallengeService(
          mfaConfigurationService,
          otpContextHelp,
          totpService,
          userRepository,
          credentialRepository,
          userDetailsService,
          redisTemplate,
          cacheProperties);

  private UserEntity user;
  private UserDetails principal;

  @BeforeEach
  void setUp() {
    cacheProperties.getRedis().setKeyPrefix("brainid");
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.increment(anyString())).thenReturn(1L);
    user = new UserEntity();
    user.setId("user-1");
    user.setUsername("alice");
    user.setEmail("alice@example.com");
    user.setPhone("13800138000");
    user.setPhoneAreaCode("86");
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    principal =
        new UserDetails(
            "user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    when(mfaConfigurationService.getEnabledMethods())
        .thenReturn(Set.of(MfaMethod.SMS, MfaMethod.EMAIL, MfaMethod.OTP));
    when(credentialRepository.findByUserIdAndMethod("user-1", MfaMethod.OTP))
        .thenReturn(Optional.empty());
  }

  @Test
  void startsAChallengeWithAllEnabledFactorsForPasswordLogin() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());

    MfaChallengeState state = service.startChallenge(request, authentication, true);

    assertThat(state.getMethods()).containsExactly(MfaMethod.SMS, MfaMethod.EMAIL, MfaMethod.OTP);
    assertThat(state.isRememberMe()).isTrue();
    assertThat(state.getExpiresAt()).isNotNull();
    assertThat(request.getSession(false).getAttribute(MfaChallengeService.CHALLENGE_SESSION_ATTRIBUTE))
        .isSameAs(state);
  }

  @Test
  void doesNotOfferTheSameEmailChannelAsThePrimaryEmailOtpFactor() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        new OtpAuthentication(principal, "alice@example.com", "mail", List.of());

    MfaChallengeState state = service.startChallenge(request, authentication, false);

    assertThat(state.getMethods()).containsExactly(MfaMethod.SMS, MfaMethod.OTP);
  }

  @Test
  void sendsAnMfaCodeToTheServerSideEmailAddressWithItsOwnPurpose() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    service.startChallenge(request, authentication, false);

    service.sendCode(request, MfaMethod.EMAIL);

    verify(otpContextHelp)
        .sendOtp(
            eq("alice@example.com"),
            eq(MailType.MFA.getCode()),
            eq(MessageNoticeChannel.MAIL));
  }

  @Test
  void verifiesTheEmailCodeAndConsumesThePendingChallenge() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    service.startChallenge(request, authentication, true);
    when(otpContextHelp.checkOtp(
            MailType.MFA.getCode(), MessageNoticeChannel.MAIL, "alice@example.com", "123456"))
        .thenReturn(true);
    when(userDetailsService.loadUserByUsername("alice")).thenReturn(principal);

    MfaCompletion completion = service.verify(request, MfaMethod.EMAIL, "123456");

    assertThat(completion.authentication()).isSameAs(authentication);
    assertThat(completion.rememberMe()).isTrue();
    assertThat(
            request.getSession(false).getAttribute(MfaChallengeService.CHALLENGE_SESSION_ATTRIBUTE))
        .isNull();
    verify(otpContextHelp)
        .checkOtp(
            MailType.MFA.getCode(),
            MessageNoticeChannel.MAIL,
            "alice@example.com",
            "123456");
  }

  @Test
  void countsAFailedVerificationAtomicallyAndKeepsTheChallengeForAnotherAttempt() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    MfaChallengeState state = service.startChallenge(request, authentication, false);
    when(otpContextHelp.checkOtp(
            MailType.MFA.getCode(), MessageNoticeChannel.MAIL, "alice@example.com", "000000"))
        .thenReturn(false);

    assertThatThrownBy(() -> service.verify(request, MfaMethod.EMAIL, "000000"))
        .isInstanceOf(BrainIdException.class);

    String key = "brainid:auth:mfa:attempt:" + state.getChallengeId();
    verify(valueOperations).increment(key);
    verify(redisTemplate).expire(eq(key), any(java.time.Duration.class));
    assertThat(
            request.getSession(false).getAttribute(MfaChallengeService.CHALLENGE_SESSION_ATTRIBUTE))
        .isSameAs(state);
  }

  @Test
  void rejectsTheSixthAttemptAndConsumesTheChallenge() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    MfaChallengeState state = service.startChallenge(request, authentication, false);
    String key = "brainid:auth:mfa:attempt:" + state.getChallengeId();
    when(valueOperations.increment(key)).thenReturn(6L);

    assertThatThrownBy(() -> service.verify(request, MfaMethod.EMAIL, "123456"))
        .isInstanceOf(BrainIdException.class);

    assertThat(
            request.getSession(false).getAttribute(MfaChallengeService.CHALLENGE_SESSION_ATTRIBUTE))
        .isNull();
    verify(redisTemplate, never()).delete(key);
    verify(valueOperations).set(eq(key), eq("6"), any(java.time.Duration.class));
  }

  @Test
  void reportsTheBindRedirectMarkerToThePopupSpa() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.getSession(true).setAttribute("bind_redirect", true);
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    service.startChallenge(request, authentication, false);

    assertThat(service.getChallenge(request).getBindRedirect()).isTrue();
  }

  @Test
  void issuesAnOtpAuthEnrollmentSecretWithoutRequiringTheClientToChooseIt() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    service.startChallenge(request, authentication, false);
    when(totpService.generateSecret()).thenReturn("ABCDEFGHIJKLMNOPQRSTUVWXYZ234567");
    when(totpService.buildOtpAuthUri("alice", "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"))
        .thenReturn("otpauth://totp/BrainID%3Aalice");

    MfaTotpSetupResult result = service.setupTotp(request);

    assertThat(result.getBound()).isFalse();
    assertThat(result.getSecret()).isEqualTo("ABCDEFGHIJKLMNOPQRSTUVWXYZ234567");
    assertThat(result.getOtpauthUri()).isEqualTo("otpauth://totp/BrainID%3Aalice");
    assertThat(service.setupTotp(request).getSecret())
        .isEqualTo("ABCDEFGHIJKLMNOPQRSTUVWXYZ234567");
  }

  @Test
  void bindsATotpCredentialOnFirstVerificationWithAnEncryptedSecret() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    service.startChallenge(request, authentication, false);
    when(totpService.generateSecret()).thenReturn("BASE32SECRET");
    when(totpService.buildOtpAuthUri("alice", "BASE32SECRET"))
        .thenReturn("otpauth://totp/BrainID%3Aalice");
    when(totpService.currentStep(anyLong())).thenReturn(1L);
    when(totpService.verify("BASE32SECRET", "123456", 1L))
        .thenReturn(java.util.OptionalLong.of(1L));
    when(userDetailsService.loadUserByUsername("alice")).thenReturn(principal);
    service.setupTotp(request);
    try (MockedStatic<EncryptContextHelp> encryption = mockStatic(EncryptContextHelp.class)) {
      encryption.when(() -> EncryptContextHelp.encrypt("BASE32SECRET")).thenReturn("cipher");

      MfaCompletion completion = service.verify(request, MfaMethod.OTP, "123456");

      assertThat(completion.authentication()).isSameAs(authentication);
      ArgumentCaptor<UserMfaCredentialEntity> captor =
          ArgumentCaptor.forClass(UserMfaCredentialEntity.class);
      verify(credentialRepository).save(captor.capture());
      assertThat(captor.getValue().getUserId()).isEqualTo("user-1");
      assertThat(captor.getValue().getMethod()).isEqualTo(MfaMethod.OTP);
      assertThat(captor.getValue().getSecret()).isEqualTo("cipher");
      assertThat(captor.getValue().getLastUsedStep()).isEqualTo(1L);
      assertThat(captor.getValue().getEnabled()).isTrue();
      assertThat(captor.getValue().getLastUsedStep()).isEqualTo(1L);
      assertThat(
              request
                  .getSession(false)
                  .getAttribute(MfaChallengeService.CHALLENGE_SESSION_ATTRIBUTE))
          .isNull();
    }
  }

  @Test
  void rejectsAReplayedTotpStepWithoutConsumingTheChallenge() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    service.startChallenge(request, authentication, false);
    UserMfaCredentialEntity credential =
        new UserMfaCredentialEntity()
            .setUserId("user-1")
            .setMethod(MfaMethod.OTP)
            .setSecret("cipher")
            .setLastUsedStep(5L)
            .setEnabled(Boolean.TRUE);
    credential.setId("credential-1");
    when(credentialRepository.findByUserIdAndMethod("user-1", MfaMethod.OTP))
        .thenReturn(Optional.of(credential));
    when(totpService.currentStep(anyLong())).thenReturn(5L);
    when(totpService.verify("BASE32SECRET", "123456", 5L))
        .thenReturn(java.util.OptionalLong.of(5L));
    try (MockedStatic<EncryptContextHelp> encryption = mockStatic(EncryptContextHelp.class)) {
      encryption.when(() -> EncryptContextHelp.decrypt("cipher")).thenReturn("BASE32SECRET");

      assertThatThrownBy(() -> service.verify(request, MfaMethod.OTP, "123456"))
          .isInstanceOf(BrainIdException.class);

      verify(credentialRepository, never()).markStepUsed(anyString(), anyLong());
      assertThat(
              request
                  .getSession(false)
                  .getAttribute(MfaChallengeService.CHALLENGE_SESSION_ATTRIBUTE))
          .isNotNull();
    }
  }

  @Test
  void rejectsAMatchingTotpStepWhenAnotherRequestAlreadyConsumedIt() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    service.startChallenge(request, authentication, false);
    UserMfaCredentialEntity credential =
        new UserMfaCredentialEntity()
            .setUserId("user-1")
            .setMethod(MfaMethod.OTP)
            .setSecret("cipher")
            .setEnabled(Boolean.TRUE);
    credential.setId("credential-1");
    when(credentialRepository.findByUserIdAndMethod("user-1", MfaMethod.OTP))
        .thenReturn(Optional.of(credential));
    when(totpService.currentStep(anyLong())).thenReturn(5L);
    when(totpService.verify("BASE32SECRET", "123456", 5L))
        .thenReturn(java.util.OptionalLong.of(5L));
    when(credentialRepository.markStepUsed("credential-1", 5L)).thenReturn(0);
    try (MockedStatic<EncryptContextHelp> encryption = mockStatic(EncryptContextHelp.class)) {
      encryption.when(() -> EncryptContextHelp.decrypt("cipher")).thenReturn("BASE32SECRET");

      assertThatThrownBy(() -> service.verify(request, MfaMethod.OTP, "123456"))
          .isInstanceOf(BrainIdException.class);
    }
  }

  @Test
  void expiresTheChallengeAndLocksItsAttemptCounter() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    MfaChallengeState state = service.startChallenge(request, authentication, false);
    state.setExpiresAt(Instant.now().minusSeconds(1));

    assertThat(service.getChallenge(request)).isNull();
    assertThat(
            request.getSession(false).getAttribute(MfaChallengeService.CHALLENGE_SESSION_ATTRIBUTE))
        .isNull();
    String key = "brainid:auth:mfa:attempt:" + state.getChallengeId();
    verify(redisTemplate, never()).delete(key);
    verify(valueOperations).set(eq(key), eq("6"), any(java.time.Duration.class));
  }

  @Test
  void keepsAnAtLimitChallengeLockedForAConcurrentRequestThatAlreadyLoadedItsState() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    MfaChallengeState state = service.startChallenge(request, authentication, false);
    String key = "brainid:auth:mfa:attempt:" + state.getChallengeId();
    when(valueOperations.increment(key)).thenReturn(6L, 7L);

    assertThatThrownBy(() -> service.verify(request, MfaMethod.EMAIL, "123456"))
        .isInstanceOf(BrainIdException.class);
    request.getSession(false).setAttribute(MfaChallengeService.CHALLENGE_SESSION_ATTRIBUTE, state);
    assertThatThrownBy(() -> service.verify(request, MfaMethod.EMAIL, "123456"))
        .isInstanceOf(BrainIdException.class);

    verify(redisTemplate, never()).delete(key);
  }

  @Test
  void rejectsAnEmailMethodThatWasNotOfferedForAnEmailPrimaryFactor() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    Authentication authentication =
        new OtpAuthentication(principal, "alice@example.com", "mail", List.of());
    service.startChallenge(request, authentication, false);

    assertThatThrownBy(() -> service.sendCode(request, MfaMethod.EMAIL))
        .isInstanceOf(BrainIdException.class);
  }
}
