package cn.tolim.brainid.synchronizer.processor;

import static cn.tolim.brainid.communal.enums.UserStatus.DISABLED;
import static cn.tolim.brainid.communal.enums.UserStatus.ENABLED;
import static cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider.DINGTALK;
import static cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider.FEISHU;
import static cn.tolim.brainid.support.constant.BrainIdConstants.SYSTEM_DEFAULT_USER_NAME;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.entity.identitysource.config.StrategyConfig;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.SyncStatus;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.enums.ViewContentType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceActionType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncHistoryRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncRecordRepository;
import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.core.message.MsgVariable;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.identitysource.core.domain.User;
import cn.tolim.brainid.identitysource.core.domain.UserDetail;
import cn.tolim.brainid.identitysource.core.exception.IdentitySourceNotExistException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordGenerator;
import cn.tolim.brainid.support.security.userdetails.DataOrigin;
import cn.tolim.brainid.support.security.userdetails.UserType;
import jakarta.persistence.EntityManager;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import lombok.Builder;
import lombok.Cleanup;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;

@Slf4j
public class AbstractIdentitySourcePostProcessor {

  protected Boolean equalsUser(User user, UserEntity entity, String identitySourceId) {

    if (user == null || user.getUserDetail() == null) {
      return false;
    }
    UserDetail userDetail = user.getUserDetail();
    return StringUtils.equals(entity.getExternalId(), user.getUserId())
        && StringUtils.equals(
            Objects.isNull(entity.getIdentitySourceId()) ? null : entity.getIdentitySourceId(),
            identitySourceId)
        && StringUtils.equals(entity.getPhoneAreaCode(), user.getPhoneAreaCode())
        && StringUtils.equals(
            StringUtils.isBlank(entity.getEmail()) ? null : entity.getEmail(),
            StringUtils.isBlank(user.getEmail()) ? null : user.getEmail())
        && StringUtils.equals(
            StringUtils.isBlank(entity.getPhone()) ? null : entity.getPhone(),
            StringUtils.isBlank(user.getPhone()) ? null : user.getPhone())
        && Objects.equals(UserStatus.ENABLED.equals(entity.getStatus()), user.getActive())
        && StringUtils.equals(entity.getFullName(), userDetail.getName())
        && StringUtils.equals(entity.getNickName(), userDetail.getNickName())
        && Objects.equals(
            Boolean.TRUE.equals(entity.getEmailVerified()), StringUtils.isNotBlank(user.getEmail()))
        && Objects.equals(
            Boolean.TRUE.equals(entity.getPhoneVerified()), StringUtils.isNotBlank(user.getPhone()));
  }

  protected void setUpdateUser(User user, UserEntity entity, IdentitySourceEntity identitySource) {
    if (StringUtils.isEmpty(entity.getAvatar())) {
      try {
        convertAvatar(user.getAvatar(), entity);
      } catch (Exception e) {
        log.error(
            Messages.get(
                "log.synchronizer.user.avatar_sync_failed_on_update",
                user.getUserId(),
                e.getMessage()));
      }
    }

    StrategyConfig.User strategyConfig = identitySource.getStrategyConfig().getUser();

    boolean enabled = false;
    if (!Objects.isNull(strategyConfig)) {
      enabled = Boolean.TRUE.equals(strategyConfig.getEnabled());
    }
    entity.setStatus(enabled || user.getActive() ? ENABLED : DISABLED);
    String phone = StringUtils.isEmpty(user.getPhone()) ? null : user.getPhone();
    String email = StringUtils.isEmpty(user.getEmail()) ? null : user.getEmail();
    entity.setPhone(phone);
    entity.setPhoneAreaCode(user.getPhoneAreaCode());
    entity.setEmail(email);
    entity.setPhoneVerified(phone != null);
    entity.setEmailVerified(email != null);
    entity.setNickName(user.getUserDetail().getNickName());
    entity.setFullName(user.getUserDetail().getName());
    entity.setIdentitySourceId(identitySource.getId());
  }

  protected UserEntity thirdPartyUserToUserEntity(User user, IdentitySourceEntity identitySource) {
    DataOrigin dataOrigin = getDataOrigin(identitySource.getProvider());
    StrategyConfig.User strategyConfig = identitySource.getStrategyConfig().getUser();

    boolean enabled = false;
    String defaultPassword = null;
    if (!Objects.isNull(strategyConfig)) {
      enabled = Boolean.TRUE.equals(strategyConfig.getEnabled());
      defaultPassword = Objects.toString(strategyConfig.getDefaultPassword());
    }
    if (StringUtils.isBlank(defaultPassword)) {
      defaultPassword = passwordGenerator.generatePassword();
    }

    UserEntity entity = new UserEntity();
    entity.setId(UUID.randomUUID().toString());
    entity.setExternalId(user.getUserId());
    String avatar = user.getAvatar();
    if (StringUtils.isNotEmpty(avatar)) {
      try {
        convertAvatar(user.getAvatar(), entity);
      } catch (Exception e) {
        log.error(
            Messages.get(
                "log.synchronizer.user.avatar_sync_failed_on_create",
                user.getUserId(),
                e.getMessage()));
      }
    }
    String email = StringUtils.isEmpty(user.getEmail()) ? null : user.getEmail();
    String phone = StringUtils.isEmpty(user.getPhone()) ? null : user.getPhone();
    entity.setEmail(email);
    entity.setPhone(phone);
    entity.setEmailVerified(email != null);
    entity.setPhoneVerified(phone != null);
    entity.setFullName(user.getUserDetail().getName());
    entity.setNickName(user.getUserDetail().getNickName());
    entity.setExpireDate(LocalDate.of(2116, 12, 31));
    entity.setPhoneAreaCode(user.getPhoneAreaCode());

    entity.setStatus(enabled || user.getActive() ? ENABLED : DISABLED);
    entity.setUsername(user.getUserId());
    entity.setUserType(UserType.USER);
    entity.setDataOrigin(dataOrigin.getType());
    entity.setIdentitySourceId(identitySource.getId());
    entity.setPassword(passwordEncoder.encode(defaultPassword));
    entity.setPasswordPlainText(defaultPassword);

    entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
    entity.setCreateTime(LocalDateTime.now());
    entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
    entity.setUpdateTime(LocalDateTime.now());
    return entity;
  }

  private void convertAvatar(String avatar, UserEntity entity) throws Exception {

    URL url = new URL(avatar);
    URLConnection urlConnection = url.openConnection();
    String contentType = urlConnection.getContentType();
    String name = FilenameUtils.getBaseName(avatar);
    String suffix = ViewContentType.getSuffix(contentType);
    @Cleanup InputStream inputStream = urlConnection.getInputStream();
    if (Objects.nonNull(inputStream)) {
      entity.setAvatar(storage.upload(name + "." + suffix, inputStream));
    }
  }

  protected static void createOrganizationMember(
      Set<OrganizationMemberEntity> createOrganizationMembers,
      UserEntity currentUser,
      OrganizationEntity organization) {
    OrganizationMemberEntity entity =
        new OrganizationMemberEntity(
            UUID.randomUUID().toString(), organization.getId(), currentUser.getId());
    entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
    entity.setCreateTime(LocalDateTime.now());
    entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
    entity.setUpdateTime(LocalDateTime.now());
    createOrganizationMembers.add(entity);
  }

  protected IdentitySourceEntity getIdentitySource(String id) {
    Optional<IdentitySourceEntity> optional = identitySourceRepository.findById(id);
    if (optional.isEmpty()) {
      throw new IdentitySourceNotExistException();
    }
    return optional.get();
  }

  protected StrategyConfig getStrategyConfig(String id) {
    IdentitySourceEntity entity = getIdentitySource(id);
    return entity.getStrategyConfig();
  }

  protected String getRootExternalId(IdentitySourceProvider provider) {
    if (DINGTALK.equals(provider)) {
      return "1";
    }
    if (FEISHU.equals(provider)) {
      return "0";
    }
    throw new IdentitySourceNotExistException();
  }

  protected DataOrigin getDataOrigin(IdentitySourceProvider provider) {
    if (DINGTALK.equals(provider)) {
      return DataOrigin.DING_TALK;
    }
    if (FEISHU.equals(provider)) {
      return DataOrigin.FEI_SHU;
    }
    throw new IdentitySourceNotExistException();
  }

  protected void publishMessage(List<UserEntity> users) {
    try {
      users.forEach(thirdPartyUser -> {
        log.info(
            Messages.get(
                "log.synchronizer.user.welcome_email_sending",
                thirdPartyUser.getUsername(),
                thirdPartyUser.getEmail(),
                thirdPartyUser.getPhone()));
        if (StringUtils.isNotEmpty(thirdPartyUser.getEmail())) {
          Map<String, Object> parameter = new HashMap<>(16);
          parameter.put(MsgVariable.PASSWORD, thirdPartyUser.getPasswordPlainText());
          mailMsgEventPublish.publish(
              MailType.RESET_PASSWORD_CONFIRM, thirdPartyUser.getEmail(), parameter);
        }
      });
    } catch (Exception e) {
      log.error(
          Messages.get("log.synchronizer.user.welcome_email_failed", e.getMessage()), e);
    }
  }

  @Data
  @Builder
  protected static class SkipUser {

    private UserEntity user;

    private IdentitySourceActionType actionType;

    private SyncStatus status;

    private String reason;
  }

  private final PasswordEncoder passwordEncoder;

  private final PasswordGenerator passwordGenerator;

  private final MailMsgEventPublish mailMsgEventPublish;

  private final Storage storage;

  protected final TransactionDefinition transactionDefinition;

  protected final PlatformTransactionManager platformTransactionManager;

  protected final EntityManager entityManager;

  protected final IdentitySourceRepository identitySourceRepository;

  protected final IdentitySourceSyncHistoryRepository identitySourceSyncHistoryRepository;

  protected final IdentitySourceSyncRecordRepository identitySourceSyncRecordRepository;

  public AbstractIdentitySourcePostProcessor(
      MailMsgEventPublish mailMsgEventPublish,
      PasswordEncoder passwordEncoder,
      PasswordGenerator passwordGenerator,
      TransactionDefinition transactionDefinition,
      PlatformTransactionManager platformTransactionManager,
      EntityManager entityManager,
      IdentitySourceRepository identitySourceRepository,
      IdentitySourceSyncHistoryRepository identitySourceSyncHistoryRepository,
      IdentitySourceSyncRecordRepository identitySourceSyncRecordRepository,
      Storage storage) {
    this.mailMsgEventPublish = mailMsgEventPublish;
    this.passwordEncoder = passwordEncoder;
    this.passwordGenerator = passwordGenerator;
    this.transactionDefinition = transactionDefinition;
    this.platformTransactionManager = platformTransactionManager;
    this.entityManager = entityManager;
    this.identitySourceRepository = identitySourceRepository;
    this.identitySourceSyncHistoryRepository = identitySourceSyncHistoryRepository;
    this.identitySourceSyncRecordRepository = identitySourceSyncRecordRepository;
    this.storage = storage;
  }
}
