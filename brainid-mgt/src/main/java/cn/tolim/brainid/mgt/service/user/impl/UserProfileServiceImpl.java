package cn.tolim.brainid.mgt.service.user.impl;

import static cn.tolim.brainid.core.message.sms.SmsMsgEventPublish.USERNAME;
import static cn.tolim.brainid.support.constant.BrainIdConstants.FORGET_PASSWORD_TOKEN_ID;
import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.EX000102;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;
import static cn.tolim.brainid.support.util.EmailUtils.isEmailValidate;
import static cn.tolim.brainid.support.util.PhoneUtils.isPhoneValidate;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.exception.UserNotFoundException;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.mgt.converter.user.UserProfileConverter;
import cn.tolim.brainid.mgt.pojo.update.user.*;
import cn.tolim.brainid.mgt.service.user.UserProfileService;
import cn.tolim.brainid.support.context.ServletContextService;
import cn.tolim.brainid.support.exception.BadParamsException;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.exception.InfoValidityFailException;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import cn.tolim.brainid.support.util.BeanUtils;
import cn.tolim.brainid.support.util.PhoneUtils;
import com.google.common.collect.Maps;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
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

@Service
public class UserProfileServiceImpl implements UserProfileService {

  private final Logger logger = LoggerFactory.getLogger(UserProfileServiceImpl.class);

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean changeInfo(UpdateUserInfoRequest param) {

    UserEntity administrator =
        userProfileConverter.userUpdateParamConvertToUserEntity(param);
    UserEntity user =
        administratorRepository.findById(SecurityUtils.getCurrentUser().getId()).orElseThrow();
    BeanUtils.merge(administrator, user, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
    administratorRepository.save(user);
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean changePassword(ChangePasswordRequest param) {

    UserEntity administrator = getCurrentUser();

    if (!passwordEncoder.matches(param.getOldPassword(), administrator.getPassword())) {
      logger.error(
          "Password change failed for user ID [{}]: current password is incorrect",
          administrator.getId());
      throw new PasswordInvalidException("The current password is incorrect");
    }

    if (passwordEncoder.matches(param.getNewPassword(), administrator.getPassword())) {
      throw new PasswordInvalidException("The new password must differ from the current password");
    }

    passwordPolicyManager.validate(administrator, param.getNewPassword());

    administrator.setPassword(passwordEncoder.encode(param.getNewPassword()));
    administrator.setLastUpdatePasswordTime(LocalDateTime.now());
    administrator.setNeedChangePassword(false);
    administratorRepository.save(administrator);
    logger.info("Password changed for user ID [{}]", administrator.getId());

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

    Optional<UserEntity> optionalAdministrator =
        administratorRepository.findByPhone(param.getPhone());
    if (optionalAdministrator.isPresent()
        && !user.getId().equals(optionalAdministrator.get().getId())) {
      throw new BrainIdException(
          "Already exists: [" + param.getPhone() + "] phone number; unbind it first");
    }
    String id = SecurityUtils.getCurrentUser().getId();
    administratorRepository.updateByIdAndPhone(id, param.getPhone());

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
    UserEntity administrator = getCurrentUser();
    Boolean checkOtp;
    if (StringUtils.isNotBlank(administrator.getEmail())) {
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

    Optional<UserEntity> optionalAdministrator =
        administratorRepository.findByEmail(param.getEmail());
    if (optionalAdministrator.isPresent()
        && !administrator.getId().equals(optionalAdministrator.get().getId())) {
      throw new BrainIdException(
          "Already exists: [" + param.getEmail() + "] email; unbind it first");
    }
    administratorRepository.updateByIdAndEmail(
        SecurityUtils.getCurrentUser().getId(), param.getEmail());
    return true;
  }

  @Override
  public Boolean forgetPasswordCode(String recipient) {
    if (isEmailValidate(recipient)) {

      Optional<UserEntity> byEmail =
          administratorRepository.findByEmail(recipient).filter(this::isAdministrator);
      if (byEmail.isPresent()) {
        otpContextHelp.sendOtp(
            recipient, MailType.FORGET_PASSWORD.getCode(), MessageNoticeChannel.MAIL);
        return true;
      }
      logger.warn("Forgot password requested for an unknown email");
    } else if (isPhoneValidate(recipient)) {

      Optional<UserEntity> byPhone =
          administratorRepository
              .findByPhone(PhoneUtils.getPhoneNumber(recipient))
              .filter(this::isAdministrator);
      if (byPhone.isPresent()) {
        otpContextHelp.sendOtp(
            recipient, SmsType.FORGET_PASSWORD.getCode(), MessageNoticeChannel.SMS);
        return true;
      }
      logger.warn("Forgot password requested for an unknown phone number");
    }
    logger.error("Forgot password requested with an invalid recipient");
    throw new BadParamsException("Enter a valid phone number or email");
  }

  @Override
  public Boolean prepareForgetPassword(String recipient, String code) {

    Boolean checkOtp = false;
    Optional<UserEntity> user = Optional.empty();
    if (isEmailValidate(recipient)) {
      user = administratorRepository.findByEmail(recipient).filter(this::isAdministrator);
      if (user.isPresent()) {
        checkOtp =
            otpContextHelp.checkOtp(
                MailType.FORGET_PASSWORD.getCode(), MessageNoticeChannel.MAIL, recipient, code);
      }
    } else if (isPhoneValidate(recipient)) {
      user =
          administratorRepository
              .findByPhone(PhoneUtils.getPhoneNumber(recipient))
              .filter(this::isAdministrator);
      if (user.isPresent()) {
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
        .set(session.getId() + tokenId, String.valueOf(user.get().getId()), 10, TimeUnit.MINUTES);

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

    Optional<UserEntity> user = administratorRepository.findById(userId);
    if (user.isPresent()) {
      UserEntity administratorEntity = user.get();
      administratorRepository.updatePassword(
          administratorEntity.getId(),
          passwordEncoder.encode(forgetPasswordRequest.getNewPassword()),
          LocalDateTime.now());
      logger.info(
          "Forgot password: password changed for user ID [{}]", administratorEntity.getId());
      removeSession(administratorEntity.getUsername());
      stringRedisTemplate.delete(redisTokenId);
      return true;
    }
    return false;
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
    Optional<UserEntity> optional = administratorRepository.findById(userId);
    if (optional.isPresent()) {
      return optional.get();
    }
    SecurityContextHolder.clearContext();
    logger.error("No user found for ID [{}]", userId);
    throw new UserNotFoundException();
  }

  public UserEntity validatedPassword(String password) {
    UserEntity user = getCurrentUser();
    boolean matches = passwordEncoder.matches(password, user.getPassword());
    if (!matches) {
      logger.error("Password mismatch for user ID [{}]", user.getId());
      throw new PasswordInvalidException("The current password is incorrect");
    }
    return user;
  }

  private final Executor executor;

  private final UserProfileConverter userProfileConverter;

  private final PasswordEncoder passwordEncoder;

  private final PasswordPolicyManager passwordPolicyManager;

  private boolean isAdministrator(UserEntity user) {
    return user.getUserType() != null && UserType.ADMIN.equals(user.getUserType());
  }

  private final UserRepository administratorRepository;

  private final SessionRegistry sessionRegistry;

  private final OtpContextHelp otpContextHelp;

  private final SmsMsgEventPublish smsMsgEventPublish;

  private final StringRedisTemplate stringRedisTemplate;

  public UserProfileServiceImpl(
      AsyncConfigurer asyncConfigurer,
      UserProfileConverter userProfileConverter,
      PasswordEncoder passwordEncoder,
      PasswordPolicyManager passwordPolicyManager,
      UserRepository administratorRepository,
      SessionRegistry sessionRegistry,
      OtpContextHelp otpContextHelp,
      SmsMsgEventPublish smsMsgEventPublish,
      StringRedisTemplate stringRedisTemplate) {
    this.executor = asyncConfigurer.getAsyncExecutor();
    this.userProfileConverter = userProfileConverter;
    this.passwordEncoder = passwordEncoder;
    this.passwordPolicyManager = passwordPolicyManager;
    this.administratorRepository = administratorRepository;
    this.sessionRegistry = sessionRegistry;
    this.otpContextHelp = otpContextHelp;
    this.smsMsgEventPublish = smsMsgEventPublish;
    this.stringRedisTemplate = stringRedisTemplate;
  }
}
