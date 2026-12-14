package cn.tolim.brainid.mgt.service.setting.impl;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_ADMIN_USERNAME;
import static cn.tolim.brainid.support.util.PhoneUtils.PLUS_SIGN;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserHistoryPasswordEntity;
import cn.tolim.brainid.communal.enums.CheckValidityType;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.mgt.converter.setting.AdministratorConverter;
import cn.tolim.brainid.mgt.pojo.query.setting.AdministratorListQuery;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorResult;
import cn.tolim.brainid.mgt.pojo.save.setting.AdministratorCreateParam;
import cn.tolim.brainid.mgt.pojo.update.setting.AdministratorUpdateParam;
import cn.tolim.brainid.mgt.service.setting.AdministratorService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.exception.InfoValidityFailException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.util.PhoneUtils;
import com.google.common.collect.Lists;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executor;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdministratorServiceImpl implements AdministratorService {

  private final Logger logger = LoggerFactory.getLogger(AdministratorServiceImpl.class);

  @Override
  public Page<AdministratorListResult> getAdministratorList(
      PageModel model, AdministratorListQuery query) {
    org.springframework.data.domain.Page<UserEntity> page =
        userRepository.findAll(
            administratorConverter.queryAdministratorListParamConvertToSpecification(query),
            PageRequest.of(model.getCurrent(), model.getPageSize()));
    return administratorConverter.entityConvertToAdministratorPaginationResult(page);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean createAdministrator(AdministratorCreateParam param) {
    UserEntity entity =
        userRepository
            .findById(param.getUserId())
            .filter(
                user ->
                    Objects.isNull(user.getUserType())
                        || UserType.USER.equals(user.getUserType()))
            .orElseThrow(
                () ->
                    new BrainIdException(
                        Messages.get("error.mgt.administrator.user_not_found")));

    entity.setUserType(UserType.ADMIN);
    userRepository.save(entity);
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getUsername())
            .type(TargetType.ADMINISTRATOR)
            .typeName(TargetType.ADMINISTRATOR.getDesc())
            .build());
    removeSession(entity.getUsername());
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean updateAdministrator(AdministratorUpdateParam param) {
    UserEntity entity =
        userRepository
            .findById(param.getId())
            .filter(this::isAdministrator)
            .orElseThrow(
                () -> new BrainIdException(Messages.get("error.mgt.administrator.not_found")));
    AuditContext.setContent(entity.getUsername());
    userRepository.save(
        administratorConverter.administratorUpdateParamConvertToEntity(param, entity));
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getUsername())
            .type(TargetType.ADMINISTRATOR)
            .typeName(TargetType.ADMINISTRATOR.getDesc())
            .build());
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean deleteAdministrator(String id) {
    UserEntity entity =
        getAdministratorEntity(
            id, Messages.get("error.mgt.administrator.delete_failed_not_found"));
    if (DEFAULT_ADMIN_USERNAME.equalsIgnoreCase(entity.getUsername())) {
      AuditContext.setContent(
          Messages.get("error.mgt.administrator.default_delete_forbidden"));
      logger.warn(AuditContext.getContent());
      throw new BrainIdException(Messages.get("error.mgt.common.operation_failed"));
    }

    // The account itself stays: deleting an administrator demotes the identity to a user.
    entity.setUserType(UserType.USER);
    userRepository.save(entity);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(entity.getUsername())
            .type(TargetType.ADMINISTRATOR)
            .build());

    removeSession(entity.getUsername());
    return true;
  }

  @Override
  public AdministratorResult getAdministrator(String id) {
    UserEntity entity =
        getAdministratorEntity(id, Messages.get("error.mgt.administrator.not_found"));
    AdministratorResult result =
        administratorConverter.entityConvertToAdministratorDetailsResult(entity);
    if (StringUtils.isNotEmpty(entity.getPhone())) {
      String phoneAreaCode =
          StringUtils.defaultString(entity.getPhoneAreaCode()).replace(PhoneUtils.PLUS_SIGN, "");
      result.setPhone(PhoneUtils.PLUS_SIGN + phoneAreaCode + entity.getPhone());
    }
    return result;
  }

  @Override
  public Boolean updateAdministratorStatus(String id, UserStatus status) {
    UserEntity entity =
        getAdministratorEntity(
            id,
            Messages.get(
                "error.mgt.administrator.status_update_failed_not_found", status.getDesc()));
    if (DEFAULT_ADMIN_USERNAME.equalsIgnoreCase(entity.getUsername())) {
      logger.warn(Messages.get("log.mgt.administrator.default_disable_forbidden"));
      throw new BrainIdException(Messages.get("error.mgt.common.operation_failed"));
    }
    AuditContext.setContent(entity.getUsername());
    entity.setStatus(status);
    userRepository.save(entity);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(entity.getUsername())
            .type(TargetType.ADMINISTRATOR)
            .build());
    if (UserStatus.DISABLED == status) {
      removeSession(entity.getUsername());
    }
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean resetAdministratorPassword(String id, String password) {
    UserEntity entity =
        getAdministratorEntity(
            id, Messages.get("error.mgt.administrator.reset_password_failed_not_found"));
    String plainPassword =
        new String(
            Base64.getUrlDecoder().decode(password.getBytes(StandardCharsets.UTF_8)),
            StandardCharsets.UTF_8);
    if (passwordEncoder.matches(plainPassword, entity.getPassword())) {
      throw new PasswordInvalidException(
          Messages.get("error.mgt.user.new_password_must_differ"));
    }
    passwordPolicyManager.validate(entity, plainPassword);

    LocalDateTime changeTime = LocalDateTime.now();
    String encodedPassword = passwordEncoder.encode(plainPassword);
    entity.setPassword(encodedPassword);
    entity.setLastUpdatePasswordTime(changeTime);
    entity.setNeedChangePassword(false);
    userRepository.save(entity);
    savePasswordHistory(entity.getId(), encodedPassword, changeTime);
    AuditContext.setTarget(
        Target.builder().id(id).name(entity.getUsername()).type(TargetType.ADMINISTRATOR).build());

    removeSession(entity.getUsername());
    return true;
  }

  @Override
  public Boolean administratorParamCheck(CheckValidityType type, String value, String id) {
    UserEntity entity = new UserEntity();
    boolean result;

    if (Objects.nonNull(id)) {
      entity = userRepository.findById(id).orElse(new UserEntity());
    }

    if (CheckValidityType.EMAIL.equals(type)) {
      if (StringUtils.equals(entity.getEmail(), value)) {
        return true;
      }
      result = !userRepository.exists(Example.of(new UserEntity().setEmail(value)));
    } else if (CheckValidityType.PHONE.equals(type)) {
      try {
        if (StringUtils.equals(
            value.replace(PLUS_SIGN, ""), entity.getPhoneAreaCode() + entity.getPhone())) {
          return true;
        }
        Phonenumber.PhoneNumber phoneNumber = PhoneNumberUtil.getInstance().parse(value, "CN");
        result =
            !userRepository.exists(
                Example.of(
                    new UserEntity()
                        .setPhone(String.valueOf(phoneNumber.getNationalNumber()))
                        .setPhoneAreaCode(String.valueOf(phoneNumber.getCountryCode()))));
      } catch (NumberParseException e) {
        logger.error(Messages.get("log.mgt.administrator.phone_validation_failed"), e);
        throw new BrainIdException(
            Messages.get("error.mgt.account.phone_validation_failed"));
      }
    } else if (CheckValidityType.USERNAME.equals(type)) {
      if (StringUtils.equals(entity.getUsername(), value)) {
        return true;
      }
      result = !userRepository.exists(Example.of(new UserEntity().setUsername(value)));
    } else {
      result = false;
    }
    return result;
  }

  @Override
  public Optional<UserEntity> findByUsernameOrPhoneOrEmail(String keyword) {
    Optional<UserEntity> byUsername = userRepository.findByUsername(keyword);
    if (byUsername.isPresent()) {
      return byUsername;
    }
    Optional<UserEntity> byPhone = userRepository.findByPhone(keyword);
    if (byPhone.isPresent()) {
      return byPhone;
    }
    return userRepository.findByEmail(keyword);
  }

  @Override
  public UserDetails getUserDetails(String userId) {
    Optional<UserEntity> optional = userRepository.findById(userId);
    return optional.map(this::getUserDetails).orElse(null);
  }

  @Override
  public UserDetails getUserDetails(UserEntity user) {
    UserType userType = user.getUserType() == null ? UserType.USER : user.getUserType();
    return user.toUserDetails(
        Lists.newArrayList(
            new org.springframework.security.core.authority.SimpleGrantedAuthority(
                userType.getType())));
  }

  private UserEntity getAdministratorEntity(String id, String message) {
    Optional<UserEntity> optional = userRepository.findById(id).filter(this::isAdministrator);
    if (optional.isEmpty()) {
      AuditContext.setContent(message);
      logger.warn(AuditContext.getContent());
      throw new BrainIdException(Messages.get("error.mgt.common.operation_failed"));
    }
    return optional.get();
  }

  private boolean isAdministrator(UserEntity entity) {
    return entity.getUserType() != null && UserType.ADMIN.equals(entity.getUserType());
  }

  private void removeSession(String username) {
    executor.execute(
        () -> {
          List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
          sessions.forEach(SessionInformation::expireNow);
        });
  }

  private void savePasswordHistory(String userId, String password, LocalDateTime changeTime) {
    UserHistoryPasswordEntity history = new UserHistoryPasswordEntity();
    history.setUserId(userId);
    history.setPassword(password);
    history.setChangeTime(changeTime);
    userHistoryPasswordRepository.save(history);
  }

  private final UserRepository userRepository;

  private final AdministratorConverter administratorConverter;

  private final PasswordEncoder passwordEncoder;

  private final SessionRegistry sessionRegistry;

  private final Executor executor;

  private final UserHistoryPasswordRepository userHistoryPasswordRepository;

  private final PasswordPolicyManager passwordPolicyManager;

  public AdministratorServiceImpl(
      UserRepository userRepository,
      AdministratorConverter administratorConverter,
      PasswordEncoder passwordEncoder,
      SessionRegistry sessionRegistry,
      AsyncConfigurer asyncConfigurer,
      UserHistoryPasswordRepository userHistoryPasswordRepository,
      PasswordPolicyManager passwordPolicyManager) {
    this.userRepository = userRepository;
    this.administratorConverter = administratorConverter;
    this.passwordEncoder = passwordEncoder;
    this.sessionRegistry = sessionRegistry;
    this.executor = asyncConfigurer.getAsyncExecutor();
    this.userHistoryPasswordRepository = userHistoryPasswordRepository;
    this.passwordPolicyManager = passwordPolicyManager;
  }
}
