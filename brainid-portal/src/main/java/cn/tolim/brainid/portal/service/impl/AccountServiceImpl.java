package cn.tolim.brainid.portal.service.impl;

import static cn.tolim.brainid.audit.enums.TargetType.*;
import static cn.tolim.brainid.core.message.sms.SmsMsgEventPublish.USERNAME;
import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.EX000102;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserHistoryPasswordEntity;
import cn.tolim.brainid.communal.entity.account.UserIdpBindEntity;
import cn.tolim.brainid.communal.entity.account.po.UserIdpBindPO;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.exception.UserNotFoundException;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserIdpRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import cn.tolim.brainid.portal.converter.AccountConverter;
import cn.tolim.brainid.portal.pojo.request.*;
import cn.tolim.brainid.portal.pojo.result.BoundIdpListResult;
import cn.tolim.brainid.portal.service.AccountService;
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
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Executor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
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

    if (passwordEncoder.matches(param.getNewPassword(), user.getPassword())) {
      throw new PasswordInvalidException(Messages.get("error.portal.password.same_as_current"));
    }

    passwordPolicyManager.validate(user, param.getNewPassword());

    String userId = SecurityUtils.getCurrentUser().getId();
    LocalDateTime changeTime = LocalDateTime.now();
    String encodedPassword = passwordEncoder.encode(param.getNewPassword());
    user.setPassword(encodedPassword);
    user.setLastUpdatePasswordTime(changeTime);
    user.setNeedChangePassword(false);
    userRepository.save(user);
    savePasswordHistory(userId, encodedPassword, changeTime);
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

    LocalDateTime changeTime = LocalDateTime.now();
    String encodedPassword = passwordEncoder.encode(param.getNewPassword());
    user.setPassword(encodedPassword);
    user.setLastUpdatePasswordTime(changeTime);
    user.setNeedChangePassword(false);
    userRepository.save(user);
    savePasswordHistory(user.getId(), encodedPassword, changeTime);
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
  @Transactional(rollbackFor = Exception.class)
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

    String phoneNumber = PhoneUtils.getPhoneNumber(param.getPhone());
    String phoneAreaCode = PhoneUtils.getPhoneAreaCode(param.getPhone());
    Optional<UserEntity> optional = userRepository.findByPhone(phoneNumber);
    if (optional.isPresent() && !user.getId().equals(optional.get().getId())) {
      throw new BrainIdException(
          Messages.get("error.portal.account.phone_in_use", param.getPhone()));
    }
    String id = SecurityUtils.getCurrentUser().getId();
    userRepository.updateByIdAndPhone(id, phoneNumber, phoneAreaCode);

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
  public List<BoundIdpListResult> getBoundIdpList() {

    List<IdentityProviderEntity> identityProviderList =
        identityProviderRepository.findByEnabledIsTrueAndDisplayedIsTrue();

    Iterable<UserIdpBindPO> userIdpBindList =
        userIdpRepository.getUserIdpBindList(SecurityUtils.getCurrentUserId());
    return accountConverter.toBoundIdpList(identityProviderList, userIdpBindList);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean unbindIdp(String id) {
    UserDetails currentUser = SecurityUtils.getCurrentUser();
    UserIdpBindEntity binding =
        userIdpRepository
            .findByIdAndUserId(id, currentUser.getId())
            .orElseThrow(
                () ->
                    new BrainIdException(
                        Messages.get("error.portal.idp.user_not_bound"), HttpStatus.NOT_FOUND));
    userIdpRepository.delete(binding);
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

  private void savePasswordHistory(String userId, String password, LocalDateTime changeTime) {
    UserHistoryPasswordEntity entity = new UserHistoryPasswordEntity();
    entity.setUserId(userId);
    entity.setPassword(password);
    entity.setChangeTime(changeTime);
    userHistoryPasswordRepository.save(entity);
  }

  private void removeSession(String username) {
    executor.execute(() -> {
      ssoSessionManager.terminateUserSessions(username);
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

  private final UserHistoryPasswordRepository userHistoryPasswordRepository;

  private final SessionRegistry sessionRegistry;

  private final SsoSessionManager ssoSessionManager;

  private final OtpContextHelp otpContextHelp;

  private final SmsMsgEventPublish smsMsgEventPublish;

  private final PasswordPolicyManager passwordPolicyManager;

  private final IdentityProviderRepository identityProviderRepository;

  private final UserIdpRepository userIdpRepository;

  public AccountServiceImpl(
      AsyncConfigurer asyncConfigurer,
      AccountConverter accountConverter,
      PasswordEncoder passwordEncoder,
      UserRepository userRepository,
      UserDetailRepository userDetailsRepository,
      UserHistoryPasswordRepository userHistoryPasswordRepository,
      SessionRegistry sessionRegistry,
      SsoSessionManager ssoSessionManager,
      OtpContextHelp otpContextHelp,
      SmsMsgEventPublish smsMsgEventPublish,
      PasswordPolicyManager passwordPolicyManager,
      IdentityProviderRepository identityProviderRepository,
      UserIdpRepository userIdpRepository) {
    this.executor = asyncConfigurer.getAsyncExecutor();
    this.accountConverter = accountConverter;
    this.passwordEncoder = passwordEncoder;
    this.userRepository = userRepository;
    this.userDetailsRepository = userDetailsRepository;
    this.userHistoryPasswordRepository = userHistoryPasswordRepository;
    this.sessionRegistry = sessionRegistry;
    this.ssoSessionManager = ssoSessionManager;
    this.otpContextHelp = otpContextHelp;
    this.smsMsgEventPublish = smsMsgEventPublish;
    this.passwordPolicyManager = passwordPolicyManager;
    this.identityProviderRepository = identityProviderRepository;
    this.userIdpRepository = userIdpRepository;
  }
}
