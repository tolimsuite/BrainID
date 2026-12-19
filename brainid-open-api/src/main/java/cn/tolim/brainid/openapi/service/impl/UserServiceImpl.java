package cn.tolim.brainid.openapi.service.impl;

import static cn.tolim.brainid.audit.enums.TargetType.USER;
import static cn.tolim.brainid.audit.enums.TargetType.USER_DETAIL;
import static cn.tolim.brainid.core.message.sms.SmsMsgEventPublish.USERNAME;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;
import static cn.tolim.brainid.support.util.PhoneUtils.getPhoneNumber;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.communal.entity.account.query.UserListQuery;
import cn.tolim.brainid.communal.enums.*;
import cn.tolim.brainid.communal.enums.app.OpenApiScope;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.message.MsgVariable;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.openapi.authorization.OpenApiAccessContext;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.converter.UserConverter;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import cn.tolim.brainid.openapi.pojo.result.UserListResult;
import cn.tolim.brainid.openapi.pojo.result.UserResult;
import cn.tolim.brainid.openapi.pojo.save.UserCreateParam;
import cn.tolim.brainid.openapi.pojo.update.UserUpdateParam;
import cn.tolim.brainid.openapi.service.UserService;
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
import java.time.LocalDate;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class UserServiceImpl implements UserService {

  @Override
  public Page<UserListResult> getUserList(PageModel pageModel, UserListQuery query) {
    openApiAccessContext.requireScope(OpenApiScope.USER_READ);
    query.setIncludeAdministrator(false);
    query.setAllowedOrganizationIds(openApiAccessContext.allowedOrganizationIds());
    org.springframework.data.domain.Page<UserPO> list =
        userRepository.getUserList(
            query, PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize()));
    return userConverter.userPoConvertToUserListResult(list);
  }

  @Override
  public void changeUserStatus(String id, UserStatus status) {
    openApiAccessContext.requireScope(OpenApiScope.USER_WRITE);
    Optional<UserEntity> optional = userRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent("Operation failed: user does not exist");
      log.warn(AuditContext.getContent());
      throw new OpenApiException(OpenApiStatus.USER_NOT_EXIST);
    }
    ensureUserIsNotAdministrator(optional.get());
    ensureUserIsAllowed(optional.get());
    AuditContext.setTarget(
        Target.builder().id(id).name(optional.get().getUsername()).type(TargetType.USER).build());
    userRepository.updateUserStatus(id, status);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void createUser(UserCreateParam param) {
    openApiAccessContext.requireScope(OpenApiScope.USER_WRITE);
    if (StringUtils.isBlank(param.getPhone()) && StringUtils.isBlank(param.getEmail())) {
      throw new OpenApiException(OpenApiStatus.NO_MOBILE_OR_EMAIL);
    }
    if (!organizationRepository.existsById(param.getOrganizationId())) {
      throw new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST);
    }
    openApiAccessContext.requireOrganizationAllowed(param.getOrganizationId());

    if (StringUtils.isNotEmpty(param.getPhone())) {
      if (!cn.tolim.brainid.support.util.PhoneUtils.isPhoneValidate(param.getPhone())) {
        throw new OpenApiException(OpenApiStatus.MOBILE_NOT_VALID);
      }
      Boolean validityPhone = userParamCheck(CheckValidityType.PHONE, param.getPhone(), null);
      if (!validityPhone) {
        throw new OpenApiException(OpenApiStatus.MOBILE_ALREADY_EXIST);
      }
    }

    if (StringUtils.isNotEmpty(param.getEmail())) {
      Boolean validityEmail = userParamCheck(CheckValidityType.EMAIL, param.getEmail(), null);
      if (!validityEmail) {
        throw new OpenApiException(OpenApiStatus.EMAIL_ALREADY_EXIST);
      }
    }
    Boolean validityUsername =
        userParamCheck(CheckValidityType.USERNAME, param.getUsername(), null);
    if (!validityUsername) {
      throw new OpenApiException(OpenApiStatus.USERNAME_ALREADY_EXIST);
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
  }

  @Override
  public UserResult getUser(String id) {
    openApiAccessContext.requireScope(OpenApiScope.USER_READ);

    Optional<UserEntity> user = userRepository.findById(id);
    Optional<UserDetailEntity> detail = userDetailsRepository.findByUserId(id);

    UserEntity userEntity = user.orElse(null);
    if (Objects.nonNull(userEntity)) {
      ensureUserIsNotAdministrator(userEntity);
      ensureUserIsAllowed(userEntity);
    }
    UserResult userResult =
        userConverter.entityConvertToUserResult(userEntity, detail.orElse(null));
    if (Objects.nonNull(userEntity) && StringUtils.isNotEmpty(userEntity.getPhone())) {
      String areaCode = StringUtils.defaultString(userEntity.getPhoneAreaCode());
      StringBuilder phoneAreaCode =
          new StringBuilder(areaCode.replace(PhoneUtils.PLUS_SIGN, ""));
      phoneAreaCode.insert(0, PhoneUtils.PLUS_SIGN);
      userResult.setPhone(phoneAreaCode + userEntity.getPhone());
    }
    return userResult;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void updateUser(UserUpdateParam param) {
    openApiAccessContext.requireScope(OpenApiScope.USER_WRITE);
    UserEntity user = getUserEntity(param.getId());
    ensureUserIsNotAdministrator(user);
    ensureUserIsAllowed(user);
    if (StringUtils.isNotBlank(param.getPhone())) {
      String phoneNumber = getPhoneNumber(param.getPhone());
      if (!PhoneUtils.isPhoneValidate(param.getPhone())) {
        throw new OpenApiException(OpenApiStatus.MOBILE_NOT_VALID);
      }
      Boolean validityPhone =
          userParamCheck(CheckValidityType.PHONE, param.getPhone(), param.getId());
      if (!validityPhone) {
        throw new OpenApiException(OpenApiStatus.MOBILE_ALREADY_EXIST);
      }
    }
    if (StringUtils.isNotBlank(param.getEmail())) {
      Boolean validityEmail =
          userParamCheck(CheckValidityType.EMAIL, param.getEmail(), param.getId());
      if (!validityEmail) {
        throw new OpenApiException(OpenApiStatus.EMAIL_ALREADY_EXIST);
      }
    }

    UserEntity toUserEntity = userConverter.userUpdateParamConvertToUserEntity(param);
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
        Target.builder().type(USER_DETAIL).id(detail.getId()).build());
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void deleteUser(String id) {
    openApiAccessContext.requireScope(OpenApiScope.USER_WRITE);
    Optional<UserEntity> optional = userRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent("Delete failed: user does not exist");
      log.warn(AuditContext.getContent());
      throw new OpenApiException(OpenApiStatus.USER_NOT_EXIST);
    }
    ensureUserIsNotAdministrator(optional.get());
    ensureUserIsAllowed(optional.get());

    userRepository.deleteById(id);

    userDetailsRepository.deleteByUserId(id);

    organizationMemberRepository.deleteByUserId(id);

    userGroupMemberRepository.deleteByUserId(id);
  }

  @Override
  public String getUserIdByParams(
      String externalId, String phoneNumber, String email, String username) {
    openApiAccessContext.requireScope(OpenApiScope.USER_READ);
    Optional<UserEntity> optional;
    if (Objects.nonNull(externalId)) {
      optional = userRepository.findByExternalId(externalId);
    } else if (Objects.nonNull(phoneNumber)) {
      optional = userRepository.findByPhone(phoneNumber);
    } else if (Objects.nonNull(email)) {
      optional = userRepository.findByEmail(email);
    } else if (Objects.nonNull(username)) {
      optional = userRepository.findByUsername(username);
    } else {
      throw new OpenApiException(OpenApiStatus.INVALID_PARAMETER);
    }
    if (optional.isPresent()) {
      ensureUserIsNotAdministrator(optional.get());
      ensureUserIsAllowed(optional.get());
      return String.valueOf(optional.get().getId());
    }
    throw new OpenApiException(OpenApiStatus.USER_NOT_EXIST);
  }

  private UserEntity getUserEntity(String id) {
    return userRepository
        .findById(id)
        .orElseThrow(() -> new OpenApiException(OpenApiStatus.USER_NOT_EXIST));
  }

  private void ensureUserIsNotAdministrator(UserEntity user) {
    if (UserType.ADMIN.equals(user.getUserType())) {
      throw new OpenApiException(OpenApiStatus.USER_NOT_EXIST);
    }
  }

  private void ensureUserIsAllowed(UserEntity user) {
    if (!openApiAccessContext.isUserAllowed(user.getId())) {
      throw new OpenApiException(OpenApiStatus.USER_NOT_ALLOWED);
    }
  }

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
        log.error(Messages.get("log.open_api.user.phone_validation_failed"), e);
        throw new OpenApiException(OpenApiStatus.MOBILE_NOT_VALID);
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

  private final UserConverter userConverter;

  private final UserRepository userRepository;

  private final OrganizationMemberRepository organizationMemberRepository;

  private final OrganizationRepository organizationRepository;

  private final UserGroupMemberRepository userGroupMemberRepository;

  private final UserDetailRepository userDetailsRepository;

  private final MailMsgEventPublish mailMsgEventPublish;

  private final SmsMsgEventPublish smsMsgEventPublish;

  private final PasswordPolicyManager passwordPolicyManager;

  private final OpenApiAccessContext openApiAccessContext;

  public UserServiceImpl(
      UserConverter userConverter,
      UserRepository userRepository,
      OrganizationMemberRepository organizationMemberRepository,
      OrganizationRepository organizationRepository,
      UserGroupMemberRepository userGroupMemberRepository,
      UserDetailRepository userDetailsRepository,
      MailMsgEventPublish mailMsgEventPublish,
      SmsMsgEventPublish smsMsgEventPublish,
      PasswordPolicyManager passwordPolicyManager,
      OpenApiAccessContext openApiAccessContext) {
    this.userConverter = userConverter;
    this.userRepository = userRepository;
    this.organizationMemberRepository = organizationMemberRepository;
    this.organizationRepository = organizationRepository;
    this.userGroupMemberRepository = userGroupMemberRepository;
    this.userDetailsRepository = userDetailsRepository;
    this.mailMsgEventPublish = mailMsgEventPublish;
    this.smsMsgEventPublish = smsMsgEventPublish;
    this.passwordPolicyManager = passwordPolicyManager;
    this.openApiAccessContext = openApiAccessContext;
  }
}
