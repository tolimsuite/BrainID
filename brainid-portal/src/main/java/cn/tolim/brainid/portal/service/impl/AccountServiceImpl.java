package cn.tolim.brainid.portal.service.impl;

import static cn.tolim.brainid.audit.enums.TargetType.*;
import static cn.tolim.brainid.core.message.sms.SmsMsgEventPublish.USERNAME;
import static cn.tolim.brainid.support.constant.BrainIdConstants.FORGET_PASSWORD_TOKEN_ID;
import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.EX000102;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;
import static cn.tolim.brainid.support.util.EmailUtils.isEmailValidate;
import static cn.tolim.brainid.support.util.PhoneUtils.isPhoneValidate;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserIdpBindPO;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.exception.UserNotFoundException;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserIdpRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.portal.converter.AccountConverter;
import cn.tolim.brainid.portal.pojo.request.*;
import cn.tolim.brainid.portal.pojo.result.BoundIdpListResult;
import cn.tolim.brainid.portal.service.AccountService;
import cn.tolim.brainid.support.context.ServletContextService;
import cn.tolim.brainid.support.exception.BadParamsException;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.exception.InfoValidityFailException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import cn.tolim.brainid.support.util.BeanUtils;
import cn.tolim.brainid.support.util.PhoneUtils;
import com.google.common.collect.Maps;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class AccountServiceImpl implements AccountService {

  private final Logger logger = LoggerFactory.getLogger(AccountServiceImpl.class);

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean changeInfo(UpdateUserInfoRequest param) {

    UserEntity toUserEntity = accountConverter.toUserEntity(param);
    UserEntity user = userRepository.findById(SecurityUtils.getCurrentUser().getId()).orElseThrow();
    BeanUtils.merge(toUserEntity, user, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
    userRepository.save(user);

    String currentUserId = SecurityUtils.getCurrentUserId();
    UserDetailEntity detail =
        userDetailsRepository
            .findByUserId(currentUserId)
            .orElse(new UserDetailEntity().setUserId(user.getId()));
    UserDetailEntity toUserDetailsEntity = accountConverter.toUserDetailEntity(param);
    toUserDetailsEntity.setId(detail.getId());
    BeanUtils.merge(toUserDetailsEntity, detail, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
    userDetailsRepository.save(detail);
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean changePassword(ChangePasswordRequest param) {

    UserEntity user = getCurrentUser();
    Boolean checkOtp =
        otpContextHelp.checkOtp(
            MessageNoticeChannel.SMS == param.getChannel()
                ? SmsType.UPDATE_PASSWORD.getCode()
                : MailType.UPDATE_PASSWORD.getCode(),
            param.getChannel(),
            MessageNoticeChannel.SMS == param.getChannel() ? user.getPhone() : user.getEmail(),
            param.getVerifyCode());
    if (!checkOtp) {
      throw new InfoValidityFailException(EX000102.getMessage());
    }

    passwordPolicyManager.validate(user, param.getNewPassword());

    userRepository.updatePassword(
        SecurityUtils.getCurrentUser().getId(),
        passwordEncoder.encode(param.getNewPassword()),
        LocalDateTime.now());
    logger.info(Messages.get("log.portal.account.password_changed", user.getId()));

    removeSession(SecurityUtils.getCurrentUserName());

    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean resetPassword(ResetPasswordRequest param) {

    UserEntity user = getCurrentUser();
    if (!passwordEncoder.matches(param.getOldPassword(), user.getPassword())) {
      logger.error(Messages.get("log.portal.account.password_reset_failed", user.getId()));
      throw new PasswordInvalidException(Messages.get("error.portal.password.incorrect_current"));
    }

    if (passwordEncoder.matches(param.getNewPassword(), user.getPassword())) {
      throw new PasswordInvalidException(Messages.get("error.portal.password.same_as_current"));
    }

    passwordPolicyManager.validate(user, param.getNewPassword());

    user.setPassword(passwordEncoder.encode(param.getNewPassword()));
    user.setLastUpdatePasswordTime(LocalDateTime.now());
    user.setNeedChangePassword(false);
    userRepository.save(user);
    logger.info(Messages.get("log.portal.account.password_reset", user.getId()));

    removeSession(SecurityUtils.getCurrentUserName());

    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean prepareChangePhone(PrepareChangePhoneRequest param) {
    UserEntity user = validatedPassword(param.getPassword());

    if (StringUtils.isNotBlank(user.getPhone())) {
      otpContextHelp.sendOtp(
          param.getPhone(), SmsType.UPDATE_PHONE.getCode(), MessageNoticeChannel.SMS);
    } else {
      otpContextHelp.sendOtp(
          param.getPhone(), SmsType.BIND_PHONE.getCode(), MessageNoticeChannel.SMS);
    }
    return true;
  }

  @Override
  public Boolean changePhone(ChangePhoneRequest param) {
    UserEntity user = getCurrentUser();
    Boolean checkOtp;
    if (StringUtils.isNotBlank(user.getPhone())) {
      checkOtp =
          otpContextHelp.checkOtp(
              SmsType.UPDATE_PHONE.getCode(),
              MessageNoticeChannel.SMS,
              param.getPhone(),
              param.getOtp());
    } else {
      checkOtp =
          otpContextHelp.checkOtp(
              SmsType.BIND_PHONE.getCode(),
              MessageNoticeChannel.SMS,
              param.getPhone(),
              param.getOtp());
    }
    if (!checkOtp) {
      throw new InfoValidityFailException(EX000102.getMessage());
    }

    Optional<UserEntity> optional = userRepository.findByPhone(param.getPhone());
    if (optional.isPresent() && !user.getId().equals(optional.get().getId())) {
      throw new BrainIdException(
          Messages.get("error.portal.account.phone_in_use", param.getPhone()));
    }
    String id = SecurityUtils.getCurrentUser().getId();
    userRepository.updateByIdAndPhone(id, param.getPhone());

    LinkedHashMap<String, String> parameter = Maps.newLinkedHashMap();
    parameter.put(USERNAME, user.getUsername());
    smsMsgEventPublish.publish(SmsType.BIND_PHONE_SUCCESS, param.getPhone(), parameter);
    return true;
  }

  @Override
  public Boolean prepareChangeEmail(PrepareChangeEmailRequest param) {
    UserEntity user = validatedPassword(param.getPassword());

    if (StringUtils.isNotBlank(user.getEmail())) {
      otpContextHelp.sendOtp(
          param.getEmail(), MailType.UPDATE_BIND_MAIL.getCode(), MessageNoticeChannel.MAIL);
    } else {
      otpContextHelp.sendOtp(
          param.getEmail(), MailType.BIND_EMAIL.getCode(), MessageNoticeChannel.MAIL);
    }
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean changeEmail(ChangeEmailRequest param) {
    UserEntity user = getCurrentUser();
    Boolean checkOtp;
    if (StringUtils.isNotBlank(user.getEmail())) {
      checkOtp =
          otpContextHelp.checkOtp(
              MailType.UPDATE_BIND_MAIL.getCode(),
              MessageNoticeChannel.MAIL,
              param.getEmail(),
              param.getOtp());
    } else {
      checkOtp =
          otpContextHelp.checkOtp(
              MailType.BIND_EMAIL.getCode(),
              MessageNoticeChannel.MAIL,
              param.getEmail(),
              param.getOtp());
    }
    if (!checkOtp) {
      throw new InfoValidityFailException(EX000102.getMessage());
    }

    Optional<UserEntity> optional = userRepository.findByEmail(param.getEmail());
    if (optional.isPresent() && !user.getId().equals(optional.get().getId())) {
      throw new BrainIdException(
          Messages.get("error.portal.account.email_in_use", param.getEmail()));
    }
    userRepository.updateByIdAndEmail(SecurityUtils.getCurrentUser().getId(), param.getEmail());
    return true;
  }

  @Override
  public Boolean prepareChangePassword(PrepareChangePasswordRequest param) {
    UserEntity user = getCurrentUser();

    if (MessageNoticeChannel.SMS == param.getChannel()) {
      otpContextHelp.sendOtp(
          user.getPhone(), SmsType.UPDATE_PASSWORD.getCode(), MessageNoticeChannel.SMS);
    } else {
      otpContextHelp.sendOtp(
          user.getEmail(), MailType.UPDATE_PASSWORD.getCode(), MessageNoticeChannel.MAIL);
    }
    return true;
  }

  @Override
  public Boolean forgetPasswordCode(String recipient) {
    if (isEmailValidate(recipient)) {

      Optional<UserEntity> byEmail = userRepository.findByEmail(recipient);
      if (byEmail.isPresent()) {
        otpContextHelp.sendOtp(
            recipient, MailType.FORGET_PASSWORD.getCode(), MessageNoticeChannel.MAIL);
        return true;
      }
      log.warn(Messages.get("log.portal.account.forget_password_unknown_email"));
    } else if (isPhoneValidate(recipient)) {

      Optional<UserEntity> optional =
          userRepository.findByPhone(PhoneUtils.getPhoneNumber(recipient));
      if (optional.isPresent()) {
        otpContextHelp.sendOtp(
            recipient, SmsType.FORGET_PASSWORD.getCode(), MessageNoticeChannel.SMS);
        return true;
      }
      log.warn(Messages.get("log.portal.account.forget_password_unknown_phone"));
    }
    log.error(Messages.get("log.portal.account.forget_password_invalid_recipient"));
    throw new BadParamsException(Messages.get("error.portal.account.invalid_recipient"));
  }

  @Override
  public Boolean prepareForgetPassword(String recipient, String code) {

    Boolean checkOtp = false;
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

  @Override
  public Boolean forgetPassword(ForgetPasswordRequest forgetPasswordRequest) {

    HttpSession session = ServletContextService.getSession();
    String redisTokenId = session.getId() + session.getAttribute(FORGET_PASSWORD_TOKEN_ID);
    String userId = stringRedisTemplate.opsForValue().get(redisTokenId);
    if (Objects.isNull(userId)) {

      session.removeAttribute(FORGET_PASSWORD_TOKEN_ID);
      return false;
    }

    Optional<UserEntity> user = userRepository.findById(userId);
    if (user.isPresent()) {
      UserEntity userEntity = user.get();
      userRepository.updatePassword(
          userEntity.getId(),
          passwordEncoder.encode(forgetPasswordRequest.getNewPassword()),
          LocalDateTime.now());
      logger.info(
          Messages.get(
              "log.portal.account.forget_password_changed",
              userEntity.getId(),
              userEntity.getUsername()));
      removeSession(userEntity.getUsername());
      stringRedisTemplate.delete(redisTokenId);
      return true;
    }
    return false;
  }

  @Override
  public List<BoundIdpListResult> getBoundIdpList() {

    List<IdentityProviderEntity> identityProviderList =
        identityProviderRepository.findByEnabledIsTrueAndDisplayedIsTrue();

    Iterable<UserIdpBindPO> userIdpBindList =
        userIdpRepository.getUserIdpBindList(SecurityUtils.getCurrentUserId());
    return accountConverter.toBoundIdpList(identityProviderList, userIdpBindList);
  }

  @Override
  public Boolean unbindIdp(String id) {
    userIdpRepository.deleteById(id);
    UserDetails currentUser = SecurityUtils.getCurrentUser();
    AuditContext.setTarget(
        Target.builder().type(USER).id(currentUser.getId()).name(currentUser.getUsername()).build(),
        Target.builder()
            .type(USER_DETAIL)
            .id(currentUser.getId())
            .name(currentUser.getUsername())
            .build(),
        Target.builder().type(USER_IDP).id(id).name("").build());
    return true;
  }

  private void removeSession(String username) {
    executor.execute(() -> {
      List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
      sessions.forEach(SessionInformation::expireNow);
    });
    SecurityContextHolder.clearContext();
  }

  public UserEntity getCurrentUser() {
    String userId = SecurityUtils.getCurrentUserId();
    Optional<UserEntity> optional = userRepository.findById(userId);
    if (optional.isPresent()) {
      return optional.get();
    }
    SecurityContextHolder.clearContext();
    logger.error(Messages.get("log.portal.account.user_not_found", userId));
    throw new UserNotFoundException();
  }

  public UserEntity validatedPassword(String password) {
    UserEntity user = getCurrentUser();
    boolean matches = passwordEncoder.matches(password, user.getPassword());
    if (!matches) {
      logger.error(Messages.get("log.portal.account.password_mismatch", user.getId()));
      throw new PasswordInvalidException(Messages.get("error.portal.password.incorrect_current"));
    }
    return user;
  }

  private final Executor executor;

  private final AccountConverter accountConverter;

  private final PasswordEncoder passwordEncoder;

  private final UserRepository userRepository;

  private final UserDetailRepository userDetailsRepository;

  private final SessionRegistry sessionRegistry;

  private final OtpContextHelp otpContextHelp;

  private final SmsMsgEventPublish smsMsgEventPublish;

  private final StringRedisTemplate stringRedisTemplate;

  private final PasswordPolicyManager passwordPolicyManager;

  private final IdentityProviderRepository identityProviderRepository;

  private final UserIdpRepository userIdpRepository;

  public AccountServiceImpl(
      AsyncConfigurer asyncConfigurer,
      AccountConverter accountConverter,
      PasswordEncoder passwordEncoder,
      UserRepository userRepository,
      UserDetailRepository userDetailsRepository,
      SessionRegistry sessionRegistry,
      OtpContextHelp otpContextHelp,
      SmsMsgEventPublish smsMsgEventPublish,
      StringRedisTemplate stringRedisTemplate,
      PasswordPolicyManager passwordPolicyManager,
      IdentityProviderRepository identityProviderRepository,
      UserIdpRepository userIdpRepository) {
    this.executor = asyncConfigurer.getAsyncExecutor();
    this.accountConverter = accountConverter;
    this.passwordEncoder = passwordEncoder;
    this.userRepository = userRepository;
    this.userDetailsRepository = userDetailsRepository;
    this.sessionRegistry = sessionRegistry;
    this.otpContextHelp = otpContextHelp;
    this.smsMsgEventPublish = smsMsgEventPublish;
    this.stringRedisTemplate = stringRedisTemplate;
    this.passwordPolicyManager = passwordPolicyManager;
    this.identityProviderRepository = identityProviderRepository;
    this.userIdpRepository = userIdpRepository;
  }
}
