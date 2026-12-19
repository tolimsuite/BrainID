package cn.tolim.brainid.auth.service;

import static cn.tolim.brainid.support.constant.BrainIdConstants.FORGET_PASSWORD_TOKEN_ID;
import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.EX000102;
import static cn.tolim.brainid.support.util.EmailUtils.isEmailValidate;
import static cn.tolim.brainid.support.util.PhoneUtils.isPhoneValidate;

import cn.tolim.brainid.auth.oidc.BackChannelLogoutSender;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserHistoryPasswordEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.exception.OtpSendTooFrequentlyException;
import cn.tolim.brainid.communal.exception.UserNotFoundException;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.support.context.ServletContextService;
import cn.tolim.brainid.support.exception.BadParamsException;
import cn.tolim.brainid.support.exception.InfoValidityFailException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import cn.tolim.brainid.support.util.PhoneUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {

  private static final Logger logger = LoggerFactory.getLogger(PasswordResetService.class);

  public Boolean forgetPasswordCode(String recipient) {
    if (!isEmailValidate(recipient) && !isPhoneValidate(recipient)) {
      logger.info(Messages.get("log.portal.account.forget_password_invalid_recipient"));
      throw new BadParamsException(Messages.get("error.portal.account.invalid_recipient"));
    }
    if (isEmailValidate(recipient)) {
      Optional<UserEntity> byEmail = userRepository.findByEmail(recipient);
      if (byEmail.isPresent()) {
        sendOtpIgnoringThrottle(
            recipient, MailType.FORGET_PASSWORD.getCode(), MessageNoticeChannel.MAIL);
      } else {
        logger.info(Messages.get("log.portal.account.forget_password_unknown_email"));
      }
      return true;
    }
    Optional<UserEntity> byPhone =
        userRepository.findByPhone(PhoneUtils.getPhoneNumber(recipient));
    if (byPhone.isPresent()) {
      sendOtpIgnoringThrottle(
          recipient, SmsType.FORGET_PASSWORD.getCode(), MessageNoticeChannel.SMS);
    } else {
      logger.info(Messages.get("log.portal.account.forget_password_unknown_phone"));
    }
    return true;
  }

  private void sendOtpIgnoringThrottle(
      String recipient, String type, MessageNoticeChannel channel) {
    try {
      otpContextHelp.sendOtp(recipient, type, channel);
    } catch (OtpSendTooFrequentlyException e) {
      logger.debug(Messages.get("error.core.otp.send_too_frequently"));
    }
  }

  public Boolean prepareForgetPassword(String recipient, String code) {
    boolean checkOtp = false;
    Optional<UserEntity> optional = Optional.empty();
    if (isEmailValidate(recipient)) {
      optional = userRepository.findByEmail(recipient);
      if (optional.isPresent()) {
        checkOtp =
            otpContextHelp.checkOtp(
                MailType.FORGET_PASSWORD.getCode(), MessageNoticeChannel.MAIL, recipient, code);
      }
    } else if (isPhoneValidate(recipient)) {
      optional = userRepository.findByPhone(PhoneUtils.getPhoneNumber(recipient));
      if (optional.isPresent()) {
        checkOtp =
            otpContextHelp.checkOtp(
                SmsType.FORGET_PASSWORD.getCode(), MessageNoticeChannel.SMS, recipient, code);
      }
    }
    if (!checkOtp) {
      throw new InfoValidityFailException(EX000102.getMessage());
    }

    String tokenId = UUID.randomUUID().toString();
    HttpSession session = ServletContextService.getSession();
    stringRedisTemplate
        .opsForValue()
        .set(
            session.getId() + tokenId,
            String.valueOf(optional.get().getId()),
            10,
            TimeUnit.MINUTES);
    session.setAttribute(FORGET_PASSWORD_TOKEN_ID, tokenId);
    return true;
  }

  @Transactional(rollbackFor = Exception.class)
  public Boolean forgetPassword(String newPassword) {
    HttpSession session = ServletContextService.getSession();
    String redisTokenId = session.getId() + session.getAttribute(FORGET_PASSWORD_TOKEN_ID);
    String userId = stringRedisTemplate.opsForValue().get(redisTokenId);
    if (Objects.isNull(userId)) {
      session.removeAttribute(FORGET_PASSWORD_TOKEN_ID);
      return false;
    }

    Optional<UserEntity> user = userRepository.findById(userId);
    if (user.isEmpty()) {
      return false;
    }
    UserEntity entity = user.get();
    if (passwordEncoder.matches(newPassword, entity.getPassword())) {
      throw new PasswordInvalidException(Messages.get("error.portal.password.same_as_current"));
    }
    passwordPolicyManager.validate(entity, newPassword);

    LocalDateTime changeTime = LocalDateTime.now();
    String encodedPassword = passwordEncoder.encode(newPassword);
    entity.setPassword(encodedPassword);
    entity.setLastUpdatePasswordTime(changeTime);
    entity.setNeedChangePassword(false);
    userRepository.save(entity);
    savePasswordHistory(entity.getId(), encodedPassword, changeTime);
    logger.info(
        Messages.get(
            "log.portal.account.forget_password_changed", entity.getId(), entity.getUsername()));
    removeSession(entity.getUsername());
    stringRedisTemplate.delete(redisTokenId);
    return true;
  }

  @Transactional(rollbackFor = Exception.class)
  public Boolean resetPassword(
      String oldPassword,
      String newPassword,
      HttpServletRequest request,
      HttpServletResponse response) {
    UserEntity user = getCurrentUser();
    if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
      logger.error(Messages.get("log.portal.account.password_reset_failed", user.getId()));
      throw new PasswordInvalidException(Messages.get("error.portal.password.incorrect_current"));
    }
    if (passwordEncoder.matches(newPassword, user.getPassword())) {
      throw new PasswordInvalidException(Messages.get("error.portal.password.same_as_current"));
    }
    passwordPolicyManager.validate(user, newPassword);

    LocalDateTime changeTime = LocalDateTime.now();
    String encodedPassword = passwordEncoder.encode(newPassword);
    user.setPassword(encodedPassword);
    user.setLastUpdatePasswordTime(changeTime);
    user.setNeedChangePassword(false);
    userRepository.save(user);
    savePasswordHistory(user.getId(), encodedPassword, changeTime);
    logger.info(Messages.get("log.portal.account.password_reset", user.getId()));
    refreshCurrentAuthentication(request, response);
    expireOtherSessions(user.getUsername(), request);
    return true;
  }

  private void refreshCurrentAuthentication(
      HttpServletRequest request, HttpServletResponse response) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !(authentication.getPrincipal() instanceof UserDetails principal)) {
      return;
    }
    principal.setNeedChangePassword(false);
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    securityContextRepository.saveContext(context, request, response);
  }

  private void expireOtherSessions(String username, HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    String currentSessionId = session == null ? null : session.getId();
    revokeAndExpireSessions(username, currentSessionId);
  }

  private UserEntity getCurrentUser() {
    String userId = SecurityUtils.getCurrentUserId();
    Optional<UserEntity> optional = userRepository.findById(userId);
    if (optional.isPresent()) {
      return optional.get();
    }
    SecurityContextHolder.clearContext();
    logger.error(Messages.get("log.portal.account.user_not_found", userId));
    throw new UserNotFoundException();
  }

  private void removeSession(String username) {
    revokeAndExpireSessions(username, null);
    SecurityContextHolder.clearContext();
  }

  private void revokeAndExpireSessions(String username, String retainedSessionId) {
    List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
    for (SessionInformation session : sessions) {
      backChannelLogoutSender.sendLogoutTokens(session.getSessionId());
      if (!session.getSessionId().equals(retainedSessionId)) {
        session.expireNow();
      }
    }
  }

  private void savePasswordHistory(String userId, String password, LocalDateTime changeTime) {
    UserHistoryPasswordEntity history = new UserHistoryPasswordEntity();
    history.setUserId(userId);
    history.setPassword(password);
    history.setChangeTime(changeTime);
    userHistoryPasswordRepository.save(history);
  }

  private final SecurityContextRepository securityContextRepository =
      new HttpSessionSecurityContextRepository();

  private final UserRepository userRepository;

  private final OtpContextHelp otpContextHelp;

  private final StringRedisTemplate stringRedisTemplate;

  private final PasswordEncoder passwordEncoder;

  private final PasswordPolicyManager passwordPolicyManager;

  private final SessionRegistry sessionRegistry;

  private final UserHistoryPasswordRepository userHistoryPasswordRepository;

  private final BackChannelLogoutSender backChannelLogoutSender;

  public PasswordResetService(
      UserRepository userRepository,
      OtpContextHelp otpContextHelp,
      StringRedisTemplate stringRedisTemplate,
      PasswordEncoder passwordEncoder,
      PasswordPolicyManager passwordPolicyManager,
      SessionRegistry sessionRegistry,
      UserHistoryPasswordRepository userHistoryPasswordRepository,
      BackChannelLogoutSender backChannelLogoutSender) {
    this.userRepository = userRepository;
    this.otpContextHelp = otpContextHelp;
    this.stringRedisTemplate = stringRedisTemplate;
    this.passwordEncoder = passwordEncoder;
    this.passwordPolicyManager = passwordPolicyManager;
    this.sessionRegistry = sessionRegistry;
    this.userHistoryPasswordRepository = userHistoryPasswordRepository;
    this.backChannelLogoutSender = backChannelLogoutSender;
  }
}
