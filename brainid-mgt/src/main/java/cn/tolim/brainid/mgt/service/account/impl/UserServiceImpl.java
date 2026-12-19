package cn.tolim.brainid.mgt.service.account.impl;

import static cn.tolim.brainid.audit.enums.TargetType.USER;
import static cn.tolim.brainid.audit.enums.TargetType.USER_DETAIL;
import static cn.tolim.brainid.core.message.sms.SmsMsgEventPublish.USERNAME;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;
import static cn.tolim.brainid.support.util.PhoneUtils.getPhoneNumber;
import static cn.tolim.brainid.support.util.PhoneUtils.isPhoneValidate;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.search.AuditSearchService;
import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserHistoryPasswordEntity;
import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.communal.entity.account.query.UserListNotInGroupQuery;
import cn.tolim.brainid.communal.entity.account.query.UserListQuery;
import cn.tolim.brainid.communal.enums.*;
import cn.tolim.brainid.communal.repository.account.*;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.core.message.MsgVariable;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import cn.tolim.brainid.mgt.converter.account.UserConverter;
import cn.tolim.brainid.mgt.pojo.result.account.BatchUserResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserLoginAuditListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserResult;
import cn.tolim.brainid.mgt.pojo.save.account.UserCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.ResetPasswordParam;
import cn.tolim.brainid.mgt.pojo.update.account.UserUpdateParam;
import cn.tolim.brainid.mgt.service.account.UserService;
import cn.tolim.brainid.support.exception.BadParamsException;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.exception.InfoValidityFailException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.util.BeanUtils;
import cn.tolim.brainid.support.util.PhoneUtils;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.stream.StreamSupport;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

  @Override
  public Page<UserListResult> getUserList(PageModel pageModel, UserListQuery query) {
    org.springframework.data.domain.Page<UserPO> list =
        userRepository.getUserList(
            query, PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize()));
    return userConverter.userPoConvertToUserListResult(list);
  }

  @Override
  public Page<UserListResult> getUserListNotInGroup(
      PageModel model, UserListNotInGroupQuery query) {
    org.springframework.data.domain.Page<UserPO> list =
        userRepository.getUserListNotInGroupId(
            query, PageRequest.of(model.getCurrent(), model.getPageSize()));
    return userConverter.userPoConvertToUserListResult(list);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean resetUserPassword(ResetPasswordParam param) {

    Optional<UserEntity> optional = userRepository.findById(param.getId());

    if (optional.isEmpty()) {
      AuditContext.setContent(Messages.get("error.mgt.user.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    UserEntity userEntity = optional.get();

    String password =
        new String(
            Base64.getUrlDecoder().decode(param.getPassword().getBytes(StandardCharsets.UTF_8)),
            StandardCharsets.UTF_8);

    passwordPolicyManager.validate(userEntity, password);
    String encryptionPassword = passwordEncoder.encode(password);
    userRepository.updatePassword(param.getId(), encryptionPassword, LocalDateTime.now());

    UserHistoryPasswordEntity userHistoryPassword = new UserHistoryPasswordEntity();
    userHistoryPassword.setUserId(String.valueOf(param.getId()));
    userHistoryPassword.setPassword(encryptionPassword);
    userHistoryPassword.setChangeTime(LocalDateTime.now());
    userHistoryPasswordRepository.save(userHistoryPassword);
    AuditContext.setTarget(
        Target.builder()
            .id(param.getId())
            .name(userEntity.getUsername())
            .type(TargetType.USER)
            .build());

    ResetPasswordParam.PasswordResetConfig passwordResetConfig = param.getPasswordResetConfig();
    if (Objects.nonNull(passwordResetConfig)
        && passwordResetConfig.getEnableNotice()
        && org.apache.commons.collections4.CollectionUtils.isNotEmpty(
            passwordResetConfig.getNoticeChannels())) {

      if (passwordResetConfig.getNoticeChannels().contains(MessageNoticeChannel.MAIL)) {
        Map<String, Object> parameter = new HashMap<>(16);
        parameter.put(MsgVariable.PASSWORD, password);
        mailMsgEventPublish.publish(
            MailType.RESET_PASSWORD_CONFIRM, userEntity.getEmail(), parameter);
      }
      if (passwordResetConfig.getNoticeChannels().contains(MessageNoticeChannel.SMS)) {
        LinkedHashMap<String, String> parameter = new LinkedHashMap<>();
        parameter.put(USERNAME, userEntity.getUsername());
        parameter.put(MsgVariable.PASSWORD, password);
        smsMsgEventPublish.publish(
            SmsType.RESET_PASSWORD_SUCCESS, userEntity.getPhone(), parameter);
      }
    }

    terminateSessions(userEntity.getUsername());
    return true;
  }

  @Override
  public boolean changeUserStatus(String id, UserStatus status) {
    Optional<UserEntity> optional = userRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(Messages.get("error.mgt.user.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    if (isAdministrator(optional.get())) {
      // Administrator identities stay under the administrator settings, including the default one.
      AuditContext.setContent(
          Messages.get("error.mgt.user.operation_failed_administrator"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(Messages.get("error.mgt.common.operation_failed"));
    }
    AuditContext.setTarget(
        Target.builder().id(id).name(optional.get().getUsername()).type(TargetType.USER).build());
    boolean updated = userRepository.updateUserStatus(id, status) > 0;
    if (updated && UserStatus.DISABLED.equals(status)) {
      terminateSessions(optional.get().getUsername());
    }
    return updated;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean createUser(UserCreateParam param) {
    if (StringUtils.isBlank(param.getPhone()) && StringUtils.isBlank(param.getEmail())) {
      throw new BrainIdException(
          Messages.get("error.mgt.account.phone_or_email_required"), HttpStatus.BAD_REQUEST);
    }

    if (StringUtils.isNotEmpty(param.getPhone())) {
      if (!isPhoneValidate(param.getPhone())) {
        throw new InfoValidityFailException(
            Messages.get("error.mgt.account.invalid_phone_format"));
      }
      Boolean validityPhone = userParamCheck(CheckValidityType.PHONE, param.getPhone(), null);
      if (!validityPhone) {
        throw new InfoValidityFailException(Messages.get("error.mgt.account.phone_exists"));
      }
    }

    if (StringUtils.isNotEmpty(param.getEmail())) {
      Boolean validityEmail = userParamCheck(CheckValidityType.EMAIL, param.getEmail(), null);
      if (!validityEmail) {
        throw new InfoValidityFailException(
            Messages.get("error.mgt.account.email_exists"));
      }
    }
    Boolean validityUsername =
        userParamCheck(CheckValidityType.USERNAME, param.getUsername(), null);
    if (!validityUsername) {
      throw new InfoValidityFailException(Messages.get("error.mgt.account.username_exists"));
    }

    UserEntity user = userConverter.userCreateParamConvertToUserEntity(param);

    passwordPolicyManager.validate(user, param.getPassword());

    userRepository.save(user);

    UserDetailEntity detail = userConverter.userCreateParamConvertToUserDetailEntity(param);
    detail.setUserId(user.getId());
    userDetailsRepository.save(detail);

    OrganizationMemberEntity member =
        new OrganizationMemberEntity(param.getOrganizationId(), user.getId());
    organizationMemberRepository.save(member);
    AuditContext.setTarget(
        Target.builder().type(USER).id(user.getId()).name(user.getUsername()).build(),
        Target.builder().type(USER_DETAIL).id(detail.getId()).name(user.getUsername()).build());

    UserCreateParam.PasswordInitializeConfig passwordInitializeConfig =
        param.getPasswordInitializeConfig();
    if (Objects.nonNull(passwordInitializeConfig)
        && Objects.nonNull(passwordInitializeConfig.getEnableNotice())
        && org.apache.commons.collections4.CollectionUtils.isNotEmpty(
            passwordInitializeConfig.getNoticeChannels())) {
      if (passwordInitializeConfig.getEnableNotice()) {
        List<MessageNoticeChannel> channels = passwordInitializeConfig.getNoticeChannels();
        if (channels.contains(MessageNoticeChannel.MAIL)) {
          Map<String, Object> parameter = new HashMap<>(16);
          parameter.put(MsgVariable.PASSWORD, param.getPassword());
          mailMsgEventPublish.publish(MailType.WELCOME_MAIL, user.getEmail(), parameter);
        }
        if (channels.contains(MessageNoticeChannel.SMS)) {
          LinkedHashMap<String, String> parameter = new LinkedHashMap<>();
          parameter.put(USERNAME, user.getUsername());
          parameter.put(MsgVariable.PASSWORD, param.getPassword());
          smsMsgEventPublish.publish(SmsType.WELCOME_SMS, user.getPhone(), parameter);
        }
      }
    }
    return true;
  }

  @Override
  public UserEntity getByExternalId(String id) {
    return userRepository.findByExternalId(id).orElse(null);
  }

  @Override
  public UserResult getUser(String id) {

    Optional<UserEntity> user = userRepository.findById(id);
    Optional<UserDetailEntity> detail = userDetailsRepository.findByUserId(id);

    UserEntity userEntity = user.orElse(null);
    UserResult userResult =
        userConverter.entityConvertToUserResult(userEntity, detail.orElse(null));
    if (Objects.nonNull(userEntity) && StringUtils.isNotEmpty(userEntity.getPhone())) {
      StringBuilder phoneAreaCode =
          new StringBuilder(userEntity.getPhoneAreaCode().replace(PhoneUtils.PLUS_SIGN, ""));
      phoneAreaCode.insert(0, PhoneUtils.PLUS_SIGN);
      userResult.setPhone(phoneAreaCode + userEntity.getPhone());
    }
    return userResult;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public boolean updateUser(UserUpdateParam param) {
    if (StringUtils.isNotBlank(param.getPhone())) {
      String phoneNumber = getPhoneNumber(param.getPhone());
      if (!isPhoneValidate(param.getPhone())) {
        throw new InfoValidityFailException(
            Messages.get("error.mgt.account.invalid_phone_format"));
      }
      Boolean validityPhone =
          userParamCheck(CheckValidityType.PHONE, param.getPhone(), param.getId());
      if (!validityPhone) {
        throw new InfoValidityFailException(Messages.get("error.mgt.account.phone_exists"));
      }
    }
    if (StringUtils.isNotBlank(param.getEmail())) {
      Boolean validityEmail =
          userParamCheck(CheckValidityType.EMAIL, param.getEmail(), param.getId());
      if (!validityEmail) {
        throw new InfoValidityFailException(
            Messages.get("error.mgt.account.email_exists"));
      }
    }

    UserEntity toUserEntity = userConverter.userUpdateParamConvertToUserEntity(param);
    UserEntity user = getUserEntity(param.getId());
    BeanUtils.merge(toUserEntity, user, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);

    if (user.getStatus().equals(UserStatus.EXPIRED_LOCKED)) {
      if (user.getExpireDate() != null && user.getExpireDate().isAfter(LocalDate.now())) {
        user.setStatus(UserStatus.ENABLED);
      }
    }
    userRepository.save(user);

    UserDetailEntity detail =
        userDetailsRepository
            .findByUserId(param.getId())
            .orElse(new UserDetailEntity().setUserId(user.getId()));
    UserDetailEntity toUserDetailsEntity =
        userConverter.userUpdateParamConvertToUserDetailsEntity(param);
    toUserDetailsEntity.setId(detail.getId());
    BeanUtils.merge(toUserDetailsEntity, detail, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
    userDetailsRepository.save(detail);
    AuditContext.setTarget(
        Target.builder().type(USER).id(user.getId()).name(user.getUsername()).build(),
        Target.builder().type(USER_DETAIL).id(detail.getId()).name(user.getUsername()).build());
    return true;
  }

  private boolean isAdministrator(UserEntity user) {
    return user.getUserType() != null && UserType.ADMIN.equals(user.getUserType());
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public boolean deleteUser(String id) {
    Optional<UserEntity> optional = userRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(Messages.get("error.mgt.user.delete_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }

    if (isAdministrator(optional.get())) {
      AuditContext.setContent(
          Messages.get("error.mgt.user.delete_failed_administrator"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(Messages.get("error.mgt.common.operation_failed"));
    }

    userRepository.deleteById(id);

    userDetailsRepository.deleteByUserId(id);

    appAccessPolicyRepository.deleteAllBySubjectId(id);

    organizationMemberRepository.deleteByUserId(id);

    userGroupMemberRepository.deleteByUserId(id);
    terminateSessions(optional.get().getUsername());
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean batchDeleteUser(String[] ids) {

    List<String> idList = Arrays.stream(ids).map(String::trim).toList();
    List<UserEntity> users = userRepository.findAllById(idList);
    boolean containsAdministrator =
        StreamSupport.stream(users.spliterator(), false).anyMatch(this::isAdministrator);
    if (containsAdministrator) {
      AuditContext.setContent(
          Messages.get("error.mgt.user.delete_failed_administrator"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(Messages.get("error.mgt.common.operation_failed"));
    }
    userRepository.deleteAllById(idList);

    userIdpRepository.deleteAllByUserIdIn(idList);

    userDetailsRepository.deleteAllByUserIdIn(idList);

    organizationMemberRepository.deleteAllByUserIdIn(idList);

    userGroupMemberRepository.deleteAllByUserIdIn(idList);
    users.forEach(user -> terminateSessions(user.getUsername()));
    return true;
  }

  @Override
  public Boolean userParamCheck(CheckValidityType type, String value, String id) {
    if (StringUtils.isEmpty(value)) {
      return true;
    }
    UserEntity entity = new UserEntity();
    boolean result = false;

    if (Objects.nonNull(id)) {
      entity = userRepository.findById(id).orElse(new UserEntity());
    }

    if (CheckValidityType.PHONE.equals(type)) {
      try {

        if (StringUtils.equals(
            value.replace(PhoneUtils.PLUS_SIGN, ""),
            entity.getPhoneAreaCode() + entity.getPhone())) {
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
        log.error(Messages.get("log.mgt.user.phone_validation_failed"), e);
        throw new BrainIdException(
            Messages.get("error.mgt.account.phone_validation_failed"));
      }
    }

    if (CheckValidityType.EMAIL.equals(type)) {
      if (StringUtils.equals(entity.getEmail(), value)) {
        return true;
      }
      result = !userRepository.exists(Example.of(new UserEntity().setEmail(value)));
    }

    if (CheckValidityType.USERNAME.equals(type)) {
      if (StringUtils.equals(entity.getUsername(), value)) {
        return true;
      }
      result = !userRepository.exists(Example.of(new UserEntity().setUsername(value)));
    }
    return result;
  }

  @Override
  public Page<UserLoginAuditListResult> findUserLoginAuditList(String id, PageModel pageModel) {
    return userConverter.documentConvertToAuditListResult(
        auditSearchService.findUserLoginAudits(id, pageModel));
  }

  @Override
  public List<BatchUserResult> batchGetUser(List<String> ids) {
    List<UserEntity> list = userRepository.findAllById(ids);
    return userConverter.entityConvertToBatchGetUserResult(list);
  }

  private UserEntity getUserEntity(String id) {
    return userRepository
        .findById(id)
        .orElseThrow(() -> new BadParamsException(Messages.get("error.mgt.user.not_found")));
  }

  private void terminateSessions(String username) {
    asyncConfigurer
        .getAsyncExecutor()
        .execute(
            () -> {
              ssoSessionManager.terminateUserSessions(username);
              sessionRegistry
                  .getAllSessions(username, false)
                  .forEach(SessionInformation::expireNow);
            });
  }

  private final UserConverter userConverter;

  private final UserRepository userRepository;

  private final UserIdpRepository userIdpRepository;

  private final AppAccessPolicyRepository appAccessPolicyRepository;

  private final PasswordEncoder passwordEncoder;

  private final OrganizationRepository organizationRepository;

  private final OrganizationMemberRepository organizationMemberRepository;

  private final UserGroupMemberRepository userGroupMemberRepository;

  private final UserDetailRepository userDetailsRepository;

  private final UserHistoryPasswordRepository userHistoryPasswordRepository;

  private final MailMsgEventPublish mailMsgEventPublish;

  private final SmsMsgEventPublish smsMsgEventPublish;

  private final PasswordPolicyManager passwordPolicyManager;

  private final AuditSearchService auditSearchService;

  private final SessionRegistry sessionRegistry;

  private final SsoSessionManager ssoSessionManager;

  private final AsyncConfigurer asyncConfigurer;
}
