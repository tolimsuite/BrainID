package cn.tolim.brainid.synchronizer.processor;

import static cn.tolim.brainid.support.constant.BrainIdConstants.SYSTEM_DEFAULT_USER_NAME;
import static java.util.stream.Collectors.toSet;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncHistoryEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncRecordEntity;
import cn.tolim.brainid.communal.entity.identitysource.config.StrategyConfig;
import cn.tolim.brainid.communal.enums.SyncStatus;
import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceActionType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceObjectType;
import cn.tolim.brainid.communal.repository.account.*;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncHistoryRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncRecordRepository;
import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import cn.tolim.brainid.identitysource.core.domain.User;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncUserPostProcessor;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.base.IdEntity;
import cn.tolim.brainid.support.security.password.PasswordGenerator;
import cn.tolim.brainid.support.util.JsonUtils;
import jakarta.persistence.EntityManager;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.util.CollectionUtils;

@Slf4j
@Component
@SuppressWarnings({"AlibabaMethodTooLong", "DuplicatedCode"})
public class DefaultIdentitySourceUserPostProcessor extends AbstractIdentitySourcePostProcessor
    implements IdentitySourceSyncUserPostProcessor {

  @Override
  public void process(
      String batch,
      String identitySourceId,
      List<User> thirdPartyUserList,
      LocalDateTime startTime,
      TriggerType triggerType) {
    ProcessDataResult processData = null;

    IdentitySourceSyncHistoryEntity history =
        saveSyncHistory(batch, identitySourceId, startTime, triggerType);

    TransactionStatus transactionStatus =
        platformTransactionManager.getTransaction(transactionDefinition);
    IdentitySourceEntity identitySource = getIdentitySource(identitySourceId);
    try {

      InitDataResult initData = initData(identitySource, thirdPartyUserList);

      processData = processData(identitySource, initData);

      validateData(processData);

      if (!CollectionUtils.isEmpty(processData.getCreateUsers())) {
        List<UserEntity> createUserList = new ArrayList<>(processData.getCreateUsers());
        userRepository.batchSave(createUserList);
      }

      if (!CollectionUtils.isEmpty(processData.getUpdateUsers())) {
        List<UserEntity> updateUserList = new ArrayList<>(processData.getUpdateUsers());
        userRepository.batchUpdate(updateUserList);
      }

      if (!CollectionUtils.isEmpty(processData.getCreateOrganizationMembers())) {
        List<OrganizationMemberEntity> organizationMemberEntityList =
            new ArrayList<>(processData.getCreateOrganizationMembers());
        organizationMemberRepository.batchSave(organizationMemberEntityList);
      }

      List<String> deleteUserIds;
      if (!CollectionUtils.isEmpty(processData.getDeleteUsers())) {
        deleteUserIds = processData.getDeleteUsers().stream().map(IdEntity::getId).toList();

        userRepository.deleteAllById(deleteUserIds);

        userDetailRepository.deleteAllByUserIdIn(deleteUserIds);

        organizationMemberRepository.deleteAllByUserIdIn(deleteUserIds);

        userGroupMemberRepository.deleteAllByUserIdIn(deleteUserIds);
      }

      if (!CollectionUtils.isEmpty(processData.getDeleteOrganizationMembers())) {
        for (String userId : processData.getDeleteOrganizationMembers().keySet()) {
          for (String orgId : processData.getDeleteOrganizationMembers().get(userId)) {
            organizationMemberRepository.deleteByOrgIdAndUserId(orgId, userId);
          }
        }
      }

      updateSyncHistory(processData, history, SyncStatus.SUCCESS);

      saveSyncHistoryRecord(history.getId(), processData);

      platformTransactionManager.commit(transactionStatus);
      if (!CollectionUtils.isEmpty(processData.getDeleteUsers())) {
        processData.getDeleteUsers().forEach(user -> terminateSessions(user.getUsername()));
      }
      if (!CollectionUtils.isEmpty(processData.getCreateUsers())
          && Boolean.TRUE.equals(identitySource.getStrategyConfig().getUser().getEmailNotify())) {

        publishMessage(new ArrayList<>(processData.getCreateUsers()));
      }
    } catch (Exception e) {
      log.error(Messages.get("log.synchronizer.user.process_failed"), e);
      platformTransactionManager.rollback(transactionStatus);
      updateSyncHistory(processData, history, SyncStatus.FAIL);
    }
  }

  private void saveSyncHistoryRecord(String historyId, ProcessDataResult processData) {

    saveCreateUsersRecord(historyId, processData.getCreateUsers());

    saveUpdateUsersRecord(historyId, processData.getUpdateUsers());

    saveDeleteUsersRecord(historyId, processData.getDeleteUsers());

    saveSkipUsersRecord(historyId, processData.getSkipUsers());
  }

  private void terminateSessions(String username) {
    if (StringUtils.isBlank(username)) {
      return;
    }
    SsoSessionManager ssoSessionManager = this.ssoSessionManagerProvider.getIfAvailable();
    if (ssoSessionManager != null) {
      ssoSessionManager.terminateUserSessions(username);
    }
    SessionRegistry sessionRegistry = this.sessionRegistryProvider.getIfAvailable();
    if (sessionRegistry != null) {
      sessionRegistry.getAllSessions(username, false).forEach(SessionInformation::expireNow);
    }
  }

  private void saveCreateUsersRecord(String historyId, Set<UserEntity> createUsers) {
    List<IdentitySourceSyncRecordEntity> list = new ArrayList<>();
    createUsers.forEach(user -> {
      IdentitySourceSyncRecordEntity entity = new IdentitySourceSyncRecordEntity();
      entity.setId(UUID.randomUUID().toString());
      entity.setSyncHistoryId(historyId);
      entity.setStatus(SyncStatus.SUCCESS);
      entity.setObjectType(IdentitySourceObjectType.USER);
      entity.setObjectId(user.getId());
      entity.setObjectName(user.getFullName());
      entity.setActionType(IdentitySourceActionType.INSERT);

      entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setCreateTime(LocalDateTime.now());
      entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setUpdateTime(LocalDateTime.now());
      list.add(entity);
    });

    identitySourceSyncRecordRepository.batchSave(list);
  }

  private void saveUpdateUsersRecord(String historyId, Set<UserEntity> updateUsers) {
    List<IdentitySourceSyncRecordEntity> list = new ArrayList<>();
    updateUsers.forEach(user -> {
      IdentitySourceSyncRecordEntity entity = new IdentitySourceSyncRecordEntity();
      entity.setId(UUID.randomUUID().toString());
      entity.setSyncHistoryId(historyId);
      entity.setStatus(SyncStatus.SUCCESS);
      entity.setObjectType(IdentitySourceObjectType.USER);
      entity.setObjectId(user.getId());
      entity.setObjectName(user.getFullName());
      entity.setActionType(IdentitySourceActionType.UPDATE);

      entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setCreateTime(LocalDateTime.now());
      entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setUpdateTime(LocalDateTime.now());
      list.add(entity);
    });

    identitySourceSyncRecordRepository.batchSave(list);
  }

  private void saveDeleteUsersRecord(String historyId, Set<UserEntity> deleteUsers) {
    List<IdentitySourceSyncRecordEntity> list = new ArrayList<>();
    deleteUsers.forEach(user -> {
      IdentitySourceSyncRecordEntity entity = new IdentitySourceSyncRecordEntity();
      entity.setId(UUID.randomUUID().toString());
      entity.setSyncHistoryId(historyId);
      entity.setStatus(SyncStatus.SUCCESS);
      entity.setObjectType(IdentitySourceObjectType.USER);
      entity.setObjectId(user.getId());
      entity.setObjectName(user.getFullName());
      entity.setActionType(IdentitySourceActionType.DELETE);

      entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setCreateTime(LocalDateTime.now());
      entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setUpdateTime(LocalDateTime.now());
      list.add(entity);
    });

    identitySourceSyncRecordRepository.batchSave(list);
  }

  private void saveSkipUsersRecord(String historyId, Set<SkipUser> skipUsers) {
    List<IdentitySourceSyncRecordEntity> list = new ArrayList<>();
    skipUsers.forEach(skipUser -> {
      UserEntity user = skipUser.getUser();
      IdentitySourceSyncRecordEntity entity = new IdentitySourceSyncRecordEntity();
      entity.setId(UUID.randomUUID().toString());
      entity.setSyncHistoryId(historyId);
      entity.setStatus(skipUser.getStatus());
      entity.setObjectType(IdentitySourceObjectType.USER);
      entity.setObjectId(user.getId());
      entity.setObjectName(user.getFullName());
      entity.setActionType(skipUser.getActionType());

      entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setCreateTime(LocalDateTime.now());
      entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setUpdateTime(LocalDateTime.now());
      entity.setDesc(skipUser.getReason());
      list.add(entity);
    });

    identitySourceSyncRecordRepository.batchSave(list);
  }

  private void updateSyncHistory(
      ProcessDataResult processData, IdentitySourceSyncHistoryEntity history, SyncStatus status) {
    if (!Objects.isNull(processData)) {
      history.setSkippedCount(processData.getSkipUsers().size());
      history.setDeletedCount(processData.getDeleteUsers().size());
      history.setUpdatedCount(processData.getUpdateUsers().size());
      history.setCreatedCount(processData.getCreateUsers().size());
    }
    history.setEndTime(LocalDateTime.now());
    history.setStatus(status);
    identitySourceSyncHistoryRepository.save(history);
  }

  @NonNull
  private IdentitySourceSyncHistoryEntity saveSyncHistory(
      String batch, String identitySourceId, LocalDateTime startTime, TriggerType triggerType) {
    IdentitySourceSyncHistoryEntity history = new IdentitySourceSyncHistoryEntity();
    history.setBatch(batch);
    history.setIdentitySourceId(identitySourceId);
    history.setStartTime(startTime);
    history.setObjectType(IdentitySourceObjectType.USER);
    history.setTriggerType(triggerType);
    history.setStatus(SyncStatus.PENDING);
    identitySourceSyncHistoryRepository.save(history);
    return history;
  }

  private InitDataResult initData(
      IdentitySourceEntity identitySource, List<User> thirdPartyUserList) {
    StrategyConfig strategyConfig = identitySource.getStrategyConfig();
    String targetId = strategyConfig.getOrganization().getTargetId();

    Map<User, Set<OrganizationEntity>> thirdPartyUserOrganizations = new HashMap<>();

    Map<UserEntity, Set<OrganizationEntity>> currentUserOrganizations = new HashMap<>();

    List<OrganizationEntity> identitySourceOrgList =
        organizationRepository.findByIdentitySourceId(identitySource.getId());
    Optional<OrganizationEntity> identitySourceRootOrg = organizationRepository.findById(targetId);

    if (identitySourceRootOrg.isPresent()
        && identitySourceOrgList.stream().noneMatch(org -> org.getId().equals(targetId))) {
      identitySourceOrgList.add(identitySourceRootOrg.get());
    }

    for (User thirdPartyUser : thirdPartyUserList) {
      List<String> deptIdList = thirdPartyUser.getDeptIdList();
      List<OrganizationEntity> list =
          identitySourceOrgList.stream()
              .filter(dept -> {
                String rootExternalId = getRootExternalId(identitySource.getProvider());
                if (deptIdList.contains(rootExternalId) && targetId.equals(dept.getId())) {
                  return true;
                }
                return deptIdList.contains(dept.getExternalId());
              })
              .toList();
      thirdPartyUserOrganizations.put(thirdPartyUser, new HashSet<>(list));
    }

    List<UserEntity> users = userRepository.findAllByIdentitySourceId(identitySource.getId());
    Map<String, OrganizationEntity> identitySourceOrgMap =
        identitySourceOrgList.stream()
            .collect(Collectors.toMap(OrganizationEntity::getId, Function.identity()));
    users.forEach(user -> {
      List<OrganizationMemberEntity> organizationMembers =
          organizationMemberRepository.findAllByUserId(user.getId());
      List<String> orgIdList =
          organizationMembers.stream().map(OrganizationMemberEntity::getOrgId).toList();
      orgIdList.forEach(orgId -> {
        OrganizationEntity organization = identitySourceOrgMap.get(orgId);
        if (organization == null) {
          return;
        }
        currentUserOrganizations
            .computeIfAbsent(user, ignored -> new HashSet<>())
            .add(organization);
      });
    });

    List<UserEntity> userNotExistOrgList =
        userRepository.findAllByOrgIdNotExistAndIdentitySourceId(identitySource.getId());
    userNotExistOrgList.forEach(user -> currentUserOrganizations.put(user, new HashSet<>()));
    return InitDataResult.builder()
        .currentUsers(currentUserOrganizations)
        .thirdPartyUsers(thirdPartyUserOrganizations)
        .build();
  }

  @Data
  @Builder
  private static class InitDataResult implements Serializable {

    @Serial private static final long serialVersionUID = 5558133274263199406L;

    private Map<User, Set<OrganizationEntity>> thirdPartyUsers;

    private Map<UserEntity, Set<OrganizationEntity>> currentUsers;
  }

  private ProcessDataResult processData(
      IdentitySourceEntity identitySource, InitDataResult initData) {

    Set<UserEntity> createUsers = new TreeSet<>(Comparator.comparing(UserEntity::getUsername)),
        updateUsers = new TreeSet<>(Comparator.comparing(UserEntity::getUsername));

    Set<SkipUser> skipUsers = new LinkedHashSet<>();

    Map<UserEntity, Set<OrganizationEntity>> currentUsers = initData.getCurrentUsers();

    Map<User, Set<OrganizationEntity>> thirdPartyUsers = initData.getThirdPartyUsers();

    Set<OrganizationMemberEntity> createOrganizationMembers = new LinkedHashSet<>();

    Map<String, Set<String>> deleteOrganizationMembers = new HashMap<>();

    currentUsers.keySet().stream()
        .filter(i ->
            thirdPartyUsers.keySet().stream()
                .map(User::getUserId)
                .collect(toSet())
                .contains(i.getExternalId()))
        .collect(toSet())
        .forEach(currentUser ->
            thirdPartyUsers
                .keySet()
                .forEach(thirdPartyUser -> {
                  if (currentUser.getExternalId().equals(thirdPartyUser.getUserId())) {
                    log.info(
                        Messages.get(
                            "log.synchronizer.user.processing", thirdPartyUser.getUserId()));

                    if (!equalsUser(thirdPartyUser, currentUser, identitySource.getId())) {

                      setUpdateUser(thirdPartyUser, currentUser, identitySource);
                      log.info(
                          Messages.get(
                              "log.synchronizer.user.update_detected",
                              thirdPartyUser.getUserId(),
                              currentUser.getUsername(),
                              currentUser.getId(),
                              JsonUtils.writeValueAsString(currentUser)));
                      updateUsers.add(currentUser);
                    } else {
                      skipUsers.add(
                          SkipUser.builder()
                              .user(currentUser)
                              .actionType(IdentitySourceActionType.UPDATE)
                              .status(SyncStatus.SKIP)
                              .reason(Messages.get("error.synchronizer.record.user_consistent"))
                              .build());
                      log.info(
                          Messages.get(
                              "log.synchronizer.user.unchanged",
                              thirdPartyUser.getUserId(),
                              currentUser.getUsername(),
                              currentUser.getId()));
                    }

                    Set<OrganizationEntity> thirdPartyOrganizations =
                        thirdPartyUsers.get(thirdPartyUser);
                    Set<OrganizationEntity> currentOrganizations = currentUsers.get(currentUser);

                    thirdPartyOrganizations.stream()
                        .filter(item -> !currentOrganizations.contains(item))
                        .collect(toSet())
                        .forEach(organization -> {
                          createOrganizationMember(
                              createOrganizationMembers, currentUser, organization);
                          log.info(
                              Messages.get(
                                  "log.synchronizer.user.membership_creating",
                                  thirdPartyUser.getUserId(),
                                  currentUser.getUsername(),
                                  currentUser.getId(),
                                  organization.getName(),
                                  organization.getId(),
                                  currentUser.getUsername(),
                                  currentUser.getId()));
                        });

                    currentOrganizations.stream()
                        .filter(item ->
                            Objects.nonNull(item) && !thirdPartyOrganizations.contains(item))
                        .collect(toSet())
                        .forEach(organization -> {
                          Set<String> ids = deleteOrganizationMembers.get(currentUser.getId());
                          log.info(
                              Messages.get(
                                  "log.synchronizer.user.membership_removing",
                                  thirdPartyUser.getUserId(),
                                  currentUser.getUsername(),
                                  currentUser.getId(),
                                  organization.getName(),
                                  organization.getId(),
                                  currentUser.getUsername(),
                                  currentUser.getId()));
                          if (org.apache.commons.collections4.CollectionUtils.isNotEmpty(ids)) {
                            ids.add(organization.getId());
                            deleteOrganizationMembers.put(currentUser.getId(), ids);
                            return;
                          }
                          deleteOrganizationMembers.put(
                              currentUser.getId(), new HashSet<>(Set.of(organization.getId())));
                        });
                    log.info(
                        Messages.get(
                            "log.synchronizer.user.finished", thirdPartyUser.getUserId()));
                  }
                }));

    thirdPartyUsers.keySet().stream()
        .filter(i ->
            !currentUsers.keySet().stream()
                .map(UserEntity::getExternalId)
                .collect(toSet())
                .contains(i.getUserId()))
        .collect(toSet())
        .forEach(thirdPartyUser -> {
          log.info(Messages.get("log.synchronizer.user.processing", thirdPartyUser.getUserId()));

          UserEntity userEntity = thirdPartyUserToUserEntity(thirdPartyUser, identitySource);
          log.info(
              Messages.get(
                  "log.synchronizer.user.creating",
                  thirdPartyUser.getUserId(),
                  JsonUtils.writeValueAsString(userEntity)));
          createUsers.add(userEntity);

          thirdPartyUsers
              .get(thirdPartyUser)
              .forEach(organization -> {
                createOrganizationMember(createOrganizationMembers, userEntity, organization);
                log.info(
                    Messages.get(
                        "log.synchronizer.user.membership_creating_for_new",
                        thirdPartyUser.getUserId(),
                        organization.getName(),
                        organization.getId(),
                        userEntity.getUsername(),
                        userEntity.getId()));
              });
          log.info(Messages.get("log.synchronizer.user.finished", thirdPartyUser.getUserId()));
        });

    Set<UserEntity> deleteUsers =
        currentUsers.keySet().stream()
            .filter(currentUser ->
                !thirdPartyUsers.keySet().stream()
                    .map(User::getUserId)
                    .collect(toSet())
                    .contains(currentUser.getExternalId()))
            .collect(toSet());
    for (UserEntity user : deleteUsers) {
      log.info(
          Messages.get(
              "log.synchronizer.user.missing_upstream", user.getUsername(), user.getId()));
    }
    return ProcessDataResult.builder()
        .createUsers(createUsers)
        .updateUsers(updateUsers)
        .skipUsers(skipUsers)
        .deleteUsers(deleteUsers)
        .createOrganizationMembers(createOrganizationMembers)
        .deleteOrganizationMembers(deleteOrganizationMembers)
        .build();
  }

  private void validateData(ProcessDataResult processData) {

    validateCreateUserData(processData);

    validateUpdateUserData(processData);
  }

  private void validateCreateUserData(ProcessDataResult processData) {
    Set<UserEntity> createUsers = processData.getCreateUsers();
    Set<SkipUser> skipUsers = processData.getSkipUsers();
    Set<OrganizationMemberEntity> createOrganizationMembers =
        processData.getCreateOrganizationMembers();
    if (!CollectionUtils.isEmpty(createUsers)) {

      List<UserEntity> existUsernames = getByUsernames(createUsers);

      List<UserEntity> existEmails = getEmails(createUsers);

      List<UserEntity> existPhones = getPhones(createUsers);
      existUsernames.forEach(user -> {
        Iterator<UserEntity> userIterator = createUsers.iterator();
        while (userIterator.hasNext()) {
          UserEntity createUser = userIterator.next();

          if (createUser.getUsername().equals(user.getUsername())) {
            log.info(
                Messages.get(
                    "log.synchronizer.user.skip_create_username_exists",
                    createUser.getExternalId(),
                    user.getUsername()));
            skipUsers.add(
                SkipUser.builder()
                    .user(createUser)
                    .actionType(IdentitySourceActionType.INSERT)
                    .status(SyncStatus.FAIL)
                    .reason(
                        Messages.get(
                            "error.synchronizer.record.username_exists",
                            createUser.getUsername()))
                    .build());
            userIterator.remove();

            createOrganizationMembers.removeIf(
                member -> member.getUserId().equals(createUser.getId()));
          }
        }
      });
      existEmails.forEach(user -> {
        Iterator<UserEntity> userIterator = createUsers.iterator();
        while (userIterator.hasNext()) {
          UserEntity createUser = userIterator.next();

          if (StringUtils.isNotBlank(createUser.getEmail())
              && createUser.getEmail().equals(user.getEmail())) {
            log.info(
                Messages.get(
                    "log.synchronizer.user.skip_create_email_exists",
                    createUser.getExternalId(),
                    user.getEmail()));
            skipUsers.add(
                SkipUser.builder()
                    .user(createUser)
                    .actionType(IdentitySourceActionType.INSERT)
                    .status(SyncStatus.FAIL)
                    .reason(
                        Messages.get(
                            "error.synchronizer.record.email_exists", createUser.getEmail()))
                    .build());
            userIterator.remove();

            createOrganizationMembers.removeIf(
                member -> member.getUserId().equals(createUser.getId()));
          }
        }
      });
      existPhones.forEach(user -> {
        Iterator<UserEntity> userIterator = createUsers.iterator();
        while (userIterator.hasNext()) {
          UserEntity createUser = userIterator.next();

          if (StringUtils.isNotBlank(createUser.getPhone())
              && createUser.getPhone().equals(user.getPhone())) {
            log.info(
                Messages.get(
                    "log.synchronizer.user.skip_create_phone_exists",
                    createUser.getExternalId(),
                    user.getPhone()));
            skipUsers.add(
                SkipUser.builder()
                    .user(createUser)
                    .actionType(IdentitySourceActionType.INSERT)
                    .status(SyncStatus.FAIL)
                    .reason(
                        Messages.get(
                            "error.synchronizer.record.phone_exists", createUser.getPhone()))
                    .build());
            userIterator.remove();

            createOrganizationMembers.removeIf(
                member -> member.getUserId().equals(createUser.getId()));
          }
        }
      });
    }
  }

  private void validateUpdateUserData(ProcessDataResult processData) {
    Set<UserEntity> updateUsers = processData.getUpdateUsers();
    Set<SkipUser> skipUsers = processData.getSkipUsers();
    if (!CollectionUtils.isEmpty(updateUsers)) {

      List<UserEntity> existUsernames = getByUsernames(updateUsers);

      List<UserEntity> existEmails = getEmails(updateUsers);

      List<UserEntity> existPhones = getPhones(updateUsers);
      existUsernames.forEach(user -> {
        Iterator<UserEntity> userIterator = updateUsers.iterator();
        while (userIterator.hasNext()) {
          UserEntity updateUser = userIterator.next();

          if (updateUser.getUsername().equals(user.getUsername())
              && !updateUser.getId().equals(user.getId())) {
            log.info(
                Messages.get(
                    "log.synchronizer.user.skip_update_username_exists",
                    updateUser.getExternalId(),
                    user.getUsername()));
            skipUsers.add(
                SkipUser.builder()
                    .user(updateUser)
                    .actionType(IdentitySourceActionType.UPDATE)
                    .status(SyncStatus.FAIL)
                    .reason(
                        Messages.get(
                            "error.synchronizer.record.username_exists",
                            updateUser.getUsername()))
                    .build());
            userIterator.remove();
          }
        }
      });
      existEmails.forEach(user -> {
        Iterator<UserEntity> userIterator = updateUsers.iterator();
        while (userIterator.hasNext()) {
          UserEntity updateUser = userIterator.next();

          if (StringUtils.isNotBlank(updateUser.getEmail())
              && updateUser.getEmail().equals(user.getEmail())
              && !updateUser.getId().equals(user.getId())) {
            log.info(
                Messages.get(
                    "log.synchronizer.user.skip_update_email_exists",
                    updateUser.getExternalId(),
                    user.getEmail()));
            skipUsers.add(
                SkipUser.builder()
                    .user(updateUser)
                    .actionType(IdentitySourceActionType.UPDATE)
                    .status(SyncStatus.FAIL)
                    .reason(
                        Messages.get(
                            "error.synchronizer.record.email_exists", updateUser.getEmail()))
                    .build());
            userIterator.remove();
          }
        }
      });
      existPhones.forEach(user -> {
        Iterator<UserEntity> userIterator = updateUsers.iterator();
        while (userIterator.hasNext()) {
          UserEntity updateUser = userIterator.next();

          if (StringUtils.isNotBlank(updateUser.getPhone())
              && updateUser.getPhone().equals(user.getPhone())
              && !updateUser.getId().equals(user.getId())) {
            log.info(
                Messages.get(
                    "log.synchronizer.user.skip_update_phone_exists",
                    updateUser.getExternalId(),
                    user.getPhone()));
            skipUsers.add(
                SkipUser.builder()
                    .user(updateUser)
                    .actionType(IdentitySourceActionType.UPDATE)
                    .status(SyncStatus.FAIL)
                    .reason(
                        Messages.get(
                            "error.synchronizer.record.phone_exists", updateUser.getPhone()))
                    .build());
            userIterator.remove();
          }
        }
      });
    }
  }

  private List<UserEntity> getPhones(Set<UserEntity> list) {
    List<String> phones = list.stream().map(UserEntity::getPhone).toList();
    return userRepository.findAllByPhoneIn(phones);
  }

  private List<UserEntity> getEmails(Set<UserEntity> userList) {
    List<String> emails = userList.stream().map(UserEntity::getEmail).toList();
    return userRepository.findAllByEmailIn(emails);
  }

  private List<UserEntity> getByUsernames(Set<UserEntity> userList) {
    List<String> usernames = userList.stream().map(UserEntity::getUsername).toList();
    return userRepository.findAllByUsernameIn(usernames);
  }

  @Data
  @Builder
  private static class ProcessDataResult implements Serializable {

    @Serial private static final long serialVersionUID = 5995750190105246430L;

    private Set<UserEntity> createUsers;

    private Set<UserEntity> updateUsers;

    private Set<SkipUser> skipUsers;

    private Set<UserEntity> deleteUsers;

    private Set<OrganizationMemberEntity> createOrganizationMembers;

    private Map<String, Set<String>> deleteOrganizationMembers;
  }

  private final UserRepository userRepository;

  private final UserDetailRepository userDetailRepository;

  private final OrganizationRepository organizationRepository;

  private final OrganizationMemberRepository organizationMemberRepository;

  private final UserGroupMemberRepository userGroupMemberRepository;

  private final ObjectProvider<SessionRegistry> sessionRegistryProvider;

  private final ObjectProvider<SsoSessionManager> ssoSessionManagerProvider;

  public DefaultIdentitySourceUserPostProcessor(
      MailMsgEventPublish mailMsgEventPublish,
      TransactionDefinition transactionDefinition,
      PlatformTransactionManager platformTransactionManager,
      EntityManager entityManager,
      IdentitySourceRepository identitySourceRepository,
      IdentitySourceSyncHistoryRepository identitySourceSyncHistoryRepository,
      IdentitySourceSyncRecordRepository identitySourceSyncRecordRepository,
      PasswordEncoder passwordEncoder,
      PasswordGenerator passwordGenerator,
      UserRepository userRepository,
      UserDetailRepository userDetailRepository,
      OrganizationMemberRepository organizationMemberRepository,
      UserGroupMemberRepository userGroupMemberRepository,
      OrganizationRepository organizationRepository,
      Storage storage,
      ObjectProvider<SessionRegistry> sessionRegistryProvider,
      ObjectProvider<SsoSessionManager> ssoSessionManagerProvider) {
    super(
        mailMsgEventPublish,
        passwordEncoder,
        passwordGenerator,
        transactionDefinition,
        platformTransactionManager,
        entityManager,
        identitySourceRepository,
        identitySourceSyncHistoryRepository,
        identitySourceSyncRecordRepository,
        storage);
    this.userRepository = userRepository;
    this.userDetailRepository = userDetailRepository;
    this.organizationMemberRepository = organizationMemberRepository;
    this.userGroupMemberRepository = userGroupMemberRepository;
    this.organizationRepository = organizationRepository;
    this.sessionRegistryProvider = sessionRegistryProvider;
    this.ssoSessionManagerProvider = ssoSessionManagerProvider;
  }
}
