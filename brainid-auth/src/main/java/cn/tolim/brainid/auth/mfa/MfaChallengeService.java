package cn.tolim.brainid.auth.mfa;

import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.BIND_REDIRECT;
import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.AccountStatusChecker;
import cn.tolim.brainid.authentication.core.authentication.OtpAuthentication;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.authn.UserMfaCredentialEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptContextHelp;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.authn.UserMfaCredentialRepository;
import cn.tolim.brainid.core.security.mfa.MfaConfigurationService;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.util.PhoneUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;

@Service
public class MfaChallengeService {

  private static final Logger logger = LoggerFactory.getLogger(MfaChallengeService.class);

  public static final String CHALLENGE_SESSION_ATTRIBUTE = "brainid.auth.mfa.challenge";

  private static final Duration CHALLENGE_TTL = Duration.ofMinutes(5);
  private static final int MAX_FAILED_ATTEMPTS = 5;

  public MfaChallengeState startChallenge(
      HttpServletRequest request, Authentication authentication, boolean rememberMe) {
    UserDetails principal = (UserDetails) authentication.getPrincipal();
    UserEntity user = findUser(principal.getId());
    MfaChallengeState state = new MfaChallengeState();
    state.setAuthentication(authentication);
    state.setChallengeId(UUID.randomUUID().toString());
    state.setRememberMe(rememberMe);
    state.setExpiresAt(Instant.now().plus(CHALLENGE_TTL));
    state.setMethods(resolveMethods(user, authentication));
    HttpSession session = request.getSession(true);
    session.setAttribute(CHALLENGE_SESSION_ATTRIBUTE, state);
    logger.info(Messages.get("log.auth.mfa.challenge_started", principal.getUsername()));
    return state;
  }

  public MfaChallengeResult getChallenge(HttpServletRequest request) {
    MfaChallengeState state = peekChallenge(request);
    if (state == null) {
      return null;
    }
    MfaChallengeResult result = new MfaChallengeResult();
    result.setMethods(List.copyOf(state.getMethods()));
    result.setTotpBound(hasTotpCredential(state.getAuthentication()));
    result.setExpiresAt(state.getExpiresAt());
    result.setBindRedirect(hasBindRedirect(request));
    return result;
  }

  public void sendCode(HttpServletRequest request, MfaMethod method) {
    MfaChallengeState state = requireChallenge(request);
    if (!state.getMethods().contains(method)) {
      throw new BrainIdException(
          Messages.get("error.auth.mfa.method_not_allowed"), HttpStatus.BAD_REQUEST);
    }
    UserEntity user = findUser(userId(state));
    if (method == MfaMethod.EMAIL) {
      if (StringUtils.isBlank(user.getEmail())) {
        throw new BrainIdException(
            Messages.get("error.auth.mfa.email_missing"), HttpStatus.BAD_REQUEST);
      }
      otpContextHelp.sendOtp(
          user.getEmail(), MailType.MFA.getCode(), MessageNoticeChannel.MAIL);
      return;
    }
    if (method == MfaMethod.SMS) {
      String recipient = smsRecipient(user);
      otpContextHelp.sendOtp(recipient, SmsType.MFA.getCode(), MessageNoticeChannel.SMS);
      return;
    }
    throw new BrainIdException(
        Messages.get("error.auth.mfa.method_not_allowed"), HttpStatus.BAD_REQUEST);
  }

  public MfaTotpSetupResult setupTotp(HttpServletRequest request) {
    MfaChallengeState state = requireChallenge(request);
    if (!state.getMethods().contains(MfaMethod.OTP)) {
      throw new BrainIdException(
          Messages.get("error.auth.mfa.method_not_allowed"), HttpStatus.BAD_REQUEST);
    }
    MfaTotpSetupResult result = new MfaTotpSetupResult();
    UserMfaCredentialEntity credential = findTotpCredential(userId(state));
    if (credential != null && Boolean.TRUE.equals(credential.getEnabled())) {
      result.setBound(Boolean.TRUE);
      return result;
    }
    if (StringUtils.isBlank(state.getPendingTotpSecret())) {
      state.setPendingTotpSecret(totpService.generateSecret());
      persistState(request, state);
    }
    result.setBound(Boolean.FALSE);
    result.setSecret(state.getPendingTotpSecret());
    result.setOtpauthUri(
        totpService.buildOtpAuthUri(state.getAuthentication().getName(), state.getPendingTotpSecret()));
    return result;
  }

  public MfaCompletion verify(HttpServletRequest request, MfaMethod method, String code) {
    MfaChallengeState state = requireChallenge(request);
    if (!state.getMethods().contains(method)) {
      throw new BrainIdException(
          Messages.get("error.auth.mfa.method_not_allowed"), HttpStatus.BAD_REQUEST);
    }
    registerAttempt(request, state);
    if (StringUtils.isBlank(code)) {
      throw new BrainIdException(
          Messages.get("error.auth.mfa.code_invalid"), HttpStatus.BAD_REQUEST);
    }
    boolean valid;
    if (method == MfaMethod.EMAIL) {
      UserEntity user = findUser(userId(state));
      valid =
          otpContextHelp.checkOtp(
              MailType.MFA.getCode(), MessageNoticeChannel.MAIL, user.getEmail(), code);
    } else if (method == MfaMethod.SMS) {
      UserEntity user = findUser(userId(state));
      valid =
          otpContextHelp.checkOtp(
              SmsType.MFA.getCode(), MessageNoticeChannel.SMS, smsRecipient(user), code);
    } else if (method == MfaMethod.OTP) {
      valid = verifyTotp(request, state, code);
    } else {
      throw new BrainIdException(
          Messages.get("error.auth.mfa.method_not_allowed"), HttpStatus.BAD_REQUEST);
    }
    if (!valid) {
      throw new BrainIdException(
          Messages.get("error.auth.mfa.code_invalid"), HttpStatus.BAD_REQUEST);
    }
    UserDetails principal = (UserDetails) state.getAuthentication().getPrincipal();
    UserDetails fresh =
        (UserDetails) userDetailsService.loadUserByUsername(principal.getUsername());
    AccountStatusChecker.check(fresh);
    clearChallenge(request, state);
    logger.info(Messages.get("log.auth.mfa.verified", userId(state), method.getCode()));
    return new MfaCompletion(state.getAuthentication(), state.isRememberMe());
  }

  private boolean verifyTotp(HttpServletRequest request, MfaChallengeState state, String code) {
    long currentStep = totpService.currentStep(Instant.now().getEpochSecond());
    UserMfaCredentialEntity credential = findTotpCredential(userId(state));
    String pendingSecret = state.getPendingTotpSecret();
    if (StringUtils.isNotBlank(pendingSecret)
        && (credential == null || !Boolean.TRUE.equals(credential.getEnabled()))) {
      OptionalLong matched = totpService.verify(pendingSecret, code, currentStep);
      if (matched.isEmpty()) {
        return false;
      }
      if (credential == null) {
        credential = new UserMfaCredentialEntity().setMethod(MfaMethod.OTP).setEnabled(Boolean.TRUE);
      }
      credential.setUserId(userId(state));
      credential.setSecret(EncryptContextHelp.encrypt(pendingSecret));
      credential.setLastUsedStep(matched.getAsLong());
      userMfaCredentialRepository.save(credential);
      state.setPendingTotpSecret(null);
      persistState(request, state);
      return true;
    }
    if (credential == null || !Boolean.TRUE.equals(credential.getEnabled())) {
      return false;
    }
    String secret = EncryptContextHelp.decrypt(credential.getSecret());
    OptionalLong matched = totpService.verify(secret, code, currentStep);
    if (matched.isEmpty()) {
      return false;
    }
    long step = matched.getAsLong();
    if (credential.getLastUsedStep() != null && credential.getLastUsedStep() >= step) {
      return false;
    }
    int updated = userMfaCredentialRepository.markStepUsed(credential.getId(), step);
    return updated != 0;
  }

  private void registerAttempt(HttpServletRequest request, MfaChallengeState state) {
    String key = attemptKey(state);
    Long attempts = redisTemplate.opsForValue().increment(key);
    if (attempts == null) {
      throw new IllegalStateException(
          Messages.get("error.auth.mfa.attempt_counter_unavailable"));
    }
    if (attempts == 1L) {
      redisTemplate.expire(key, CHALLENGE_TTL);
    }
    if (attempts > MAX_FAILED_ATTEMPTS) {
      clearChallenge(request, state);
      throw new BrainIdException(
          Messages.get("error.auth.mfa.too_many_attempts"), HttpStatus.TOO_MANY_REQUESTS);
    }
  }

  private String attemptKey(MfaChallengeState state) {
    return cacheProperties.getRedis().getKeyPrefix()
        + COLON
        + "auth"
        + COLON
        + "mfa"
        + COLON
        + "attempt"
        + COLON
        + state.getChallengeId();
  }

  private List<MfaMethod> resolveMethods(UserEntity user, Authentication authentication) {
    List<MfaMethod> enabled = new ArrayList<>(mfaConfigurationService.getEnabledMethods());
    enabled.sort(Comparator.naturalOrder());
    List<MfaMethod> methods = new ArrayList<>();
    String primaryFactor = primaryFactor(authentication);
    for (MfaMethod method : enabled) {
      if (method == MfaMethod.EMAIL
          && StringUtils.isNotBlank(user.getEmail())
          && !IdentityProviderType.MAIL.value().equalsIgnoreCase(primaryFactor)) {
        methods.add(method);
      } else if (method == MfaMethod.SMS
          && StringUtils.isNotBlank(user.getPhone())
          && StringUtils.isNotBlank(user.getPhoneAreaCode())
          && !IdentityProviderType.SMS.value().equalsIgnoreCase(primaryFactor)) {
        methods.add(method);
      } else if (method == MfaMethod.OTP) {
        methods.add(method);
      }
    }
    return methods;
  }

  private String primaryFactor(Authentication authentication) {
    if (authentication instanceof OtpAuthentication otpAuthentication) {
      return otpAuthentication.getType();
    }
    return null;
  }

  private boolean hasBindRedirect(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    return session != null && Boolean.TRUE.equals(session.getAttribute(BIND_REDIRECT));
  }

  private MfaChallengeState peekChallenge(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session == null) {
      return null;
    }
    Object attribute = session.getAttribute(CHALLENGE_SESSION_ATTRIBUTE);
    if (!(attribute instanceof MfaChallengeState state)) {
      return null;
    }
    if (!state.getExpiresAt().isAfter(Instant.now())
        || StringUtils.isBlank(state.getChallengeId())) {
      clearChallenge(request, state);
      logger.info(Messages.get("log.auth.mfa.challenge_expired"));
      return null;
    }
    return state;
  }

  private MfaChallengeState requireChallenge(HttpServletRequest request) {
    MfaChallengeState state = peekChallenge(request);
    if (state == null) {
      throw new BrainIdException(
          Messages.get("error.auth.mfa.challenge_expired"), HttpStatus.UNAUTHORIZED);
    }
    return state;
  }

  private void clearChallenge(HttpServletRequest request, MfaChallengeState state) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.removeAttribute(CHALLENGE_SESSION_ATTRIBUTE);
    }
    if (state != null && StringUtils.isNotBlank(state.getChallengeId())) {
      redisTemplate
          .opsForValue()
          .set(
              attemptKey(state),
              String.valueOf(MAX_FAILED_ATTEMPTS + 1),
              CHALLENGE_TTL);
    }
  }

  private void persistState(HttpServletRequest request, MfaChallengeState state) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.setAttribute(CHALLENGE_SESSION_ATTRIBUTE, state);
    }
  }

  private boolean hasTotpCredential(Authentication authentication) {
    UserDetails principal = (UserDetails) authentication.getPrincipal();
    UserMfaCredentialEntity credential = findTotpCredential(principal.getId());
    return credential != null && Boolean.TRUE.equals(credential.getEnabled());
  }

  private UserMfaCredentialEntity findTotpCredential(String userId) {
    return userMfaCredentialRepository.findByUserIdAndMethod(userId, MfaMethod.OTP).orElse(null);
  }

  private UserEntity findUser(String userId) {
    return userRepository
        .findById(userId)
        .orElseThrow(
            () ->
                new BrainIdException(
                    Messages.get("error.auth.mfa.user_not_found"), HttpStatus.UNAUTHORIZED));
  }

  private String smsRecipient(UserEntity user) {
    if (StringUtils.isBlank(user.getPhone()) || StringUtils.isBlank(user.getPhoneAreaCode())) {
      throw new BrainIdException(
          Messages.get("error.auth.mfa.phone_missing"), HttpStatus.BAD_REQUEST);
    }
    String areaCode = user.getPhoneAreaCode().trim();
    if (!areaCode.startsWith(PhoneUtils.PLUS_SIGN)) {
      areaCode = PhoneUtils.PLUS_SIGN + areaCode;
    }
    return areaCode + user.getPhone().trim();
  }

  private String userId(MfaChallengeState state) {
    return ((UserDetails) state.getAuthentication().getPrincipal()).getId();
  }

  private final MfaConfigurationService mfaConfigurationService;
  private final OtpContextHelp otpContextHelp;
  private final TotpService totpService;
  private final UserRepository userRepository;
  private final UserMfaCredentialRepository userMfaCredentialRepository;
  private final UserDetailsService userDetailsService;
  private final StringRedisTemplate redisTemplate;
  private final CacheProperties cacheProperties;

  public MfaChallengeService(
      MfaConfigurationService mfaConfigurationService,
      OtpContextHelp otpContextHelp,
      TotpService totpService,
      UserRepository userRepository,
      UserMfaCredentialRepository userMfaCredentialRepository,
      UserDetailsService userDetailsService,
      StringRedisTemplate redisTemplate,
      CacheProperties cacheProperties) {
    this.mfaConfigurationService = mfaConfigurationService;
    this.otpContextHelp = otpContextHelp;
    this.totpService = totpService;
    this.userRepository = userRepository;
    this.userMfaCredentialRepository = userMfaCredentialRepository;
    this.userDetailsService = userDetailsService;
    this.redisTemplate = redisTemplate;
    this.cacheProperties = cacheProperties;
  }
}
