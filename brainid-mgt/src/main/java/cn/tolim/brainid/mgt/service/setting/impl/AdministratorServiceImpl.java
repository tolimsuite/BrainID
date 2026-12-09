package cn.tolim.brainid.mgt.service.setting.impl;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_ADMIN_USERNAME;
import static cn.tolim.brainid.support.util.PhoneUtils.*;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.setting.AdministratorEntity;
import cn.tolim.brainid.communal.enums.CheckValidityType;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.setting.AdministratorRepository;
import cn.tolim.brainid.mgt.converter.setting.AdministratorConverter;
import cn.tolim.brainid.mgt.pojo.query.setting.AdministratorListQuery;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorResult;
import cn.tolim.brainid.mgt.pojo.save.setting.AdministratorCreateParam;
import cn.tolim.brainid.mgt.pojo.update.setting.AdministratorUpdateParam;
import cn.tolim.brainid.mgt.service.setting.AdministratorService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.exception.InfoValidityFailException;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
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
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StopWatch;

@Service
public class AdministratorServiceImpl implements AdministratorService {

  private final Logger logger = LoggerFactory.getLogger(AdministratorServiceImpl.class);

  @Override
  public Page<AdministratorListResult> getAdministratorList(
      PageModel model, AdministratorListQuery query) {
    Specification<AdministratorEntity> specification =
        administratorConverter.queryAdministratorListParamConvertToSpecification(query);
    org.springframework.data.domain.Page<AdministratorEntity> page =
        administratorRepository.findAll(
            specification, PageRequest.of(model.getCurrent(), model.getPageSize()));
    return administratorConverter.entityConvertToAdministratorPaginationResult(page);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean createAdministrator(AdministratorCreateParam param) {

    if (StringUtils.isBlank(param.getPhone()) && StringUtils.isBlank(param.getEmail())) {
      throw new BrainIdException("Enter a phone number or email", HttpStatus.BAD_REQUEST);
    }

    if (StringUtils.isNotEmpty(param.getPhone())) {
      if (!isPhoneValidate(param.getPhone())) {
        throw new InfoValidityFailException("Invalid phone number format");
      }
      Boolean validityPhone =
          administratorParamCheck(CheckValidityType.PHONE, param.getPhone(), null);
      if (!validityPhone) {
        throw new InfoValidityFailException("Phone number already exists");
      }
    }

    if (StringUtils.isNotEmpty(param.getEmail())) {
      Boolean validityEmail =
          administratorParamCheck(CheckValidityType.EMAIL, param.getEmail(), null);
      if (!validityEmail) {
        throw new InfoValidityFailException("Email already exists");
      }
    }
    Boolean validityUsername =
        administratorParamCheck(CheckValidityType.USERNAME, param.getUsername(), null);
    if (!validityUsername) {
      throw new InfoValidityFailException("Username already exists");
    }
    AdministratorEntity entity =
        administratorConverter.administratorCreateParamConvertToEntity(param);
    administratorRepository.save(entity);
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
  public Boolean updateAdministrator(AdministratorUpdateParam param) {

    AdministratorEntity entity =
        administratorRepository
            .findById(param.getId())
            .orElseThrow(() -> new BrainIdException("Administrator does not exist"));
    AuditContext.setContent(entity.getUsername());
    administratorRepository.save(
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
    AdministratorEntity administratorEntity =
        getAdministrator(id, "Delete failed: administrator does not exist");
    if (administratorEntity.getUsername().equals(DEFAULT_ADMIN_USERNAME)) {
      AuditContext.setContent("The default super administrator cannot be deleted");
      logger.warn(AuditContext.getContent());
      throw new BrainIdException("Operation failed");
    }

    administratorRepository.deleteById(id);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(administratorEntity.getUsername())
            .type(TargetType.ADMINISTRATOR)
            .build());

    removeSession(administratorEntity.getUsername());
    return true;
  }

  @Override
  public Boolean updateAdministratorStatus(String id, UserStatus status) {
    AdministratorEntity administratorEntity =
        getAdministrator(id, status.getDesc() + "Failed: administrator does not exist");
    AuditContext.setContent(administratorEntity.getUsername());
    Optional<AdministratorEntity> optional = administratorRepository.findById(id);
    if (optional.isPresent() && optional.get().getUsername().equals(DEFAULT_ADMIN_USERNAME)) {
      logger.warn("The default super administrator cannot be disabled");
      throw new BrainIdException("Operation failed");
    }
    administratorRepository.updateStatus(id, status);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(administratorEntity.getUsername())
            .type(TargetType.ADMINISTRATOR)
            .build());
    if (UserStatus.DISABLED == status) {

      removeSession(administratorEntity.getUsername());
    }
    return true;
  }

  @NonNull
  private AdministratorEntity getAdministrator(String id, String message) {
    Optional<AdministratorEntity> optional = administratorRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(message);
      logger.warn(AuditContext.getContent());
      throw new BrainIdException("Operation failed");
    }
    return optional.get();
  }

  @Override
  public Boolean resetAdministratorPassword(String id, String password) {
    AdministratorEntity entity =
        getAdministrator(id, "Password reset failed: administrator does not exist");
    password =
        new String(
            Base64.getUrlDecoder().decode(password.getBytes(StandardCharsets.UTF_8)),
            StandardCharsets.UTF_8);
    password = passwordEncoder.encode(password);
    administratorRepository.updatePassword(id, password, LocalDateTime.now());
    AuditContext.setTarget(
        Target.builder().id(id).name(entity.getUsername()).type(TargetType.ADMINISTRATOR).build());

    removeSession(entity.getUsername());
    return true;
  }

  @Override
  public void forceResetAdministratorPassword(String username, String password) {
    AdministratorEntity adminEntity = getAdministratorByUsername(username);
    forceResetAdministratorPassword(adminEntity, password);
  }

  @Override
  public void forceResetAdministratorPassword(AdministratorEntity adminEntity, String password) {
    boolean matches = passwordEncoder.matches(password, adminEntity.getPassword());
    if (matches) {
      logger.error(
          "The new password matches the current password for user ID [{}]", adminEntity.getId());
      throw new PasswordInvalidException("The new password must differ from the current password");
    }
    password = passwordEncoder.encode(password);
    adminEntity.setPassword(password);
    adminEntity.setLastUpdatePasswordTime(LocalDateTime.now());
    adminEntity.setNeedChangePassword(false);

    administratorRepository.save(adminEntity);
    AuditContext.setTarget(
        Target.builder()
            .id(adminEntity.getId())
            .name(adminEntity.getUsername())
            .type(TargetType.ADMINISTRATOR)
            .build());

    removeSession(adminEntity.getUsername());
  }

  @Override
  public AdministratorEntity getAdministratorByUsername(String username) {
    return administratorRepository
        .findByUsername(username)
        .orElseThrow(() -> {
          AuditContext.setContent("Password reset failed: administrator does not exist");
          logger.warn(AuditContext.getContent());
          return new BrainIdException("Operation failed");
        });
  }

  private void removeSession(String username) {

    executor.execute(() -> {
      List<SessionInformation> sessions = sessionRegistry.getAllSessions(username, false);
      sessions.forEach(SessionInformation::expireNow);
    });
  }

  @Override
  public Boolean administratorParamCheck(CheckValidityType type, String value, String id) {
    AdministratorEntity entity = new AdministratorEntity();
    boolean result = false;

    if (Objects.nonNull(id)) {
      entity = administratorRepository.findById(id).orElse(new AdministratorEntity());
    }

    if (CheckValidityType.EMAIL.equals(type)) {
      if (StringUtils.equals(entity.getEmail(), value)) {
        return true;
      }
      result =
          !administratorRepository.exists(Example.of(new AdministratorEntity().setEmail(value)));
    }

    if (CheckValidityType.PHONE.equals(type)) {
      try {

        if (StringUtils.equals(
            value.replace(PLUS_SIGN, ""), entity.getPhoneAreaCode() + entity.getPhone())) {
          return true;
        }
        Phonenumber.PhoneNumber phoneNumber = PhoneNumberUtil.getInstance().parse(value, "CN");
        result =
            !administratorRepository.exists(
                Example.of(
                    new AdministratorEntity()
                        .setPhone(String.valueOf(phoneNumber.getNationalNumber()))
                        .setPhoneAreaCode(String.valueOf(phoneNumber.getCountryCode()))));
      } catch (NumberParseException e) {
        logger.error("Phone number validation failed", e);
        throw new BrainIdException("Phone number validation failed");
      }
    }

    if (CheckValidityType.USERNAME.equals(type)) {
      if (StringUtils.equals(entity.getUsername(), value)) {
        return true;
      }
      result =
          !administratorRepository.exists(Example.of(new AdministratorEntity().setUsername(value)));
    }
    return result;
  }

  @Override
  public Optional<AdministratorEntity> findByUsernameOrPhoneOrEmail(String keyword) {
    StopWatch stopWatch = new StopWatch();
    stopWatch.start();

    CompletableFuture<Optional<AdministratorEntity>> findByUsernameFuture =
        CompletableFuture.supplyAsync(() -> administratorRepository.findByUsername(keyword));

    CompletableFuture<Optional<AdministratorEntity>> findByPhoneFuture =
        CompletableFuture.supplyAsync(() -> administratorRepository.findByPhone(keyword));

    CompletableFuture<Optional<AdministratorEntity>> findByEmailFuture =
        CompletableFuture.supplyAsync(() -> administratorRepository.findByEmail(keyword));

    CompletableFuture<Optional<AdministratorEntity>> combinedFuture =
        CompletableFuture.allOf(findByUsernameFuture, findByPhoneFuture, findByEmailFuture)
            .thenApply(voided -> {
              try {
                if (findByUsernameFuture.get().isPresent()) {
                  return findByUsernameFuture.get();
                } else if (findByPhoneFuture.get().isPresent()) {
                  return findByPhoneFuture.get();
                } else {
                  return findByEmailFuture.get();
                }
              } catch (InterruptedException | ExecutionException e) {
                return Optional.empty();
              }
            });

    try {

      return combinedFuture.get();
    } catch (InterruptedException | ExecutionException e) {

      return Optional.empty();
    } finally {

      stopWatch.stop();
      logger.info(
          "Administrator lookup by username, phone or email took {} ms",
          stopWatch.getTotalTimeMillis());
    }
  }

  @Override
  public UserDetails getUserDetails(String userId) {
    Optional<AdministratorEntity> optional = administratorRepository.findById(userId);
    return optional.map(this::getUserDetails).orElse(null);
  }

  @Override
  public UserDetails getUserDetails(AdministratorEntity administrator) {
    Set<GrantedAuthority> authorities = new HashSet<>();
    authorities.add(new SimpleGrantedAuthority(UserType.ADMIN.getType()));
    return administrator.toUserDetails(Lists.newArrayList(authorities));
  }

  @Override
  public AdministratorResult getAdministrator(String id) {
    AdministratorEntity administrator = administratorRepository.findById(id).orElse(null);
    AdministratorResult result =
        administratorConverter.entityConvertToAdministratorDetailsResult(administrator);
    if (Objects.nonNull(administrator) && StringUtils.isNotEmpty(administrator.getPhone())) {
      StringBuilder phoneAreaCode =
          new StringBuilder(administrator.getPhoneAreaCode().replace(PhoneUtils.PLUS_SIGN, ""));
      phoneAreaCode.insert(0, PhoneUtils.PLUS_SIGN);
      result.setPhone(phoneAreaCode + administrator.getPhone());
    }
    return result;
  }

  private final Executor executor;

  private final AdministratorConverter administratorConverter;

  private final AdministratorRepository administratorRepository;

  private final PasswordEncoder passwordEncoder;

  private final SessionRegistry sessionRegistry;

  public AdministratorServiceImpl(
      AdministratorConverter administratorConverter,
      AdministratorRepository administratorRepository,
      PasswordEncoder passwordEncoder,
      AsyncConfigurer asyncConfigurer,
      SessionRegistry sessionRegistry) {
    this.administratorConverter = administratorConverter;
    this.administratorRepository = administratorRepository;
    this.passwordEncoder = passwordEncoder;
    this.executor = asyncConfigurer.getAsyncExecutor();
    this.sessionRegistry = sessionRegistry;
  }
}
