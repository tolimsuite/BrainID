package cn.tolim.brainid.synchronizer.processor;

import static cn.tolim.brainid.support.constant.BrainIdConstants.PATH_SEPARATOR;
import static cn.tolim.brainid.support.constant.BrainIdConstants.SYSTEM_DEFAULT_USER_NAME;
import static java.util.stream.Collectors.toSet;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEventRecordEntity;
import cn.tolim.brainid.communal.enums.SyncStatus;
import cn.tolim.brainid.communal.enums.account.OrganizationType;
import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceActionType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceObjectType;
import cn.tolim.brainid.communal.repository.account.*;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceEventRecordRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncHistoryRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncRecordRepository;
import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import cn.tolim.brainid.identitysource.core.domain.Dept;
import cn.tolim.brainid.identitysource.core.domain.User;
import cn.tolim.brainid.identitysource.core.enums.IdentitySourceEventReceiveType;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceEventPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.modal.IdentitySourceEventProcessData;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.base.IdEntity;
import cn.tolim.brainid.support.security.password.PasswordGenerator;
import cn.tolim.brainid.support.util.JsonUtils;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StopWatch;

@Slf4j
@Component
@SuppressWarnings({"rawtypes", "unchecked", "DuplicatedCode"})
public class DefaultIdentitySourceEventPostProcessor extends AbstractIdentitySourcePostProcessor
    implements IdentitySourceEventPostProcessor {

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void process(IdentitySourceEventProcessData eventData) {
    log.info(Messages.get("log.synchronizer.event.processing", eventData));
    StopWatch stopWatch = new StopWatch();
    stopWatch.start();
    IdentitySourceEventReceiveType eventType = eventData.getEventType();
    IdentitySourceEntity identitySource = getIdentitySource(eventData.getId());
    LocalDateTime eventTime = eventData.getEventTime();

    if (IdentitySourceEventReceiveType.USER_ADD.equals(eventType)) {
      createUsers(eventData.getData(), eventTime, identitySource);

    } else if (IdentitySourceEventReceiveType.USER_MODIFY.equals(eventType)) {
      modifyUsers(eventData.getData(), eventTime, identitySource);

    } else if (IdentitySourceEventReceiveType.USER_LEAVE.equals(eventType)) {
      leaveUsers(eventData.getData(), eventTime, identitySource);

    } else if (IdentitySourceEventReceiveType.DEPT_CREATE.equals(eventType)) {
      createOrganizations(eventData.getData(), eventTime, identitySource);

    } else if (IdentitySourceEventReceiveType.DEPT_MODIFY.equals(eventType)) {
      modifyOrganizations(eventData.getData(), eventTime, identitySource);

    } else if (IdentitySourceEventReceiveType.DEPT_REMOVE.equals(eventType)) {
      removeOrganizations(eventData.getData(), eventTime, identitySource);
    } else {
      throw new BrainIdException(
          Messages.get(
              "error.synchronizer.event.invalid_provider_callback",
              eventData.getProvider().getName()));
    }
    stopWatch.stop();
    log.info(Messages.get("log.synchronizer.event.finished", stopWatch.getTotalTimeMillis()));
  }

  void createUsers(
      List<User> thirdPartyUserList, LocalDateTime eventTime, IdentitySourceEntity identitySource) {
    List<IdentitySourceEventRecordEntity> records = new ArrayList<>();
    List<UserEntity> createUsers = new ArrayList<>();
    Set<OrganizationMemberEntity> createOrganizationMembers = new HashSet<>();
    String targetId = identitySource.getStrategyConfig().getOrganization().getTargetId();

    List<UserEntity> existUsernames =
        getByUsernames(thirdPartyUserList.stream().map(User::getUserId).toList());

    List<UserEntity> existEmails =
        getEmails(thirdPartyUserList.stream().map(User::getEmail).toList());

    List<UserEntity> existPhones =
        getPhones(thirdPartyUserList.stream().map(User::getPhone).toList());
    thirdPartyUserList.forEach(thirdPartyUser -> {
      log.info(
          Messages.get(
              "log.synchronizer.event.user_create_processing", thirdPartyUser.getUserId()));
      UserEntity createUser = thirdPartyUserToUserEntity(thirdPartyUser, identitySource);
      log.info(
          Messages.get(
              "log.synchronizer.event.user_creating",
              thirdPartyUser.getUserId(),
              JsonUtils.writeValueAsString(createUser)));
      if (existUsernames.stream()
          .anyMatch(user -> createUser.getUsername().equals(user.getUsername()))) {
        log.info(
            Messages.get(
                "log.synchronizer.user.skip_create_username_exists",
                createUser.getExternalId(),
                createUser.getUsername()));
        addRecord(
            eventTime,
            identitySource,
            createUser.getId(),
            createUser.getFullName(),
            records,
            SyncStatus.FAIL,
            IdentitySourceObjectType.USER,
            IdentitySourceActionType.INSERT,
            Messages.get(
                "error.synchronizer.record.username_exists", createUser.getUsername()));
        return;
      }
      if (StringUtils.isNotBlank(createUser.getEmail())
          && existEmails.stream().anyMatch(user -> createUser.getEmail().equals(user.getEmail()))) {
        log.info(
            Messages.get(
                "log.synchronizer.user.skip_create_email_exists",
                createUser.getExternalId(),
                createUser.getEmail()));
        addRecord(
            eventTime,
            identitySource,
            createUser.getId(),
            createUser.getFullName(),
            records,
            SyncStatus.FAIL,
            IdentitySourceObjectType.USER,
            IdentitySourceActionType.INSERT,
            Messages.get(
                "error.synchronizer.record.email_exists", createUser.getEmail()));
        return;
      }
      if (StringUtils.isNotBlank(createUser.getPhone())
          && existPhones.stream().anyMatch(user -> createUser.getPhone().equals(user.getPhone()))) {
        log.info(
            Messages.get(
                "log.synchronizer.user.skip_create_phone_exists",
                createUser.getExternalId(),
                createUser.getPhone()));
        addRecord(
            eventTime,
            identitySource,
            createUser.getId(),
            createUser.getFullName(),
            records,
            SyncStatus.FAIL,
            IdentitySourceObjectType.USER,
            IdentitySourceActionType.INSERT,
            Messages.get(
                "error.synchronizer.record.phone_exists", createUser.getPhone()));
        return;
      }
      createUsers.add(createUser);

      List<OrganizationEntity> organizationList =
          organizationRepository.findByIdentitySourceIdAndExternalIdIn(
              identitySource.getId(), thirdPartyUser.getDeptIdList());

      if (thirdPartyUser.getDeptIdList().stream()
          .anyMatch(deptId -> deptId.equals(getRootExternalId(identitySource.getProvider())))) {
        organizationRepository.findById(targetId).ifPresent(organizationList::add);
      }
      organizationList.forEach(organization -> {
        log.info(
            Messages.get(
                "log.synchronizer.event.membership_creating",
                thirdPartyUser.getUserId(),
                organization.getName(),
                organization.getId(),
                createUser.getUsername(),
                createUser.getId()));
        createOrganizationMember(createOrganizationMembers, createUser, organization);
      });
      addRecord(
          eventTime,
          identitySource,
          createUser.getId(),
          createUser.getFullName(),
          records,
          SyncStatus.SUCCESS,
          IdentitySourceObjectType.USER,
          IdentitySourceActionType.INSERT,
          Messages.get("error.synchronizer.record.created"));
      log.info(
          Messages.get(
              "log.synchronizer.event.user_create_finished", thirdPartyUser.getUserId()));
    });

    userRepository.batchSave(createUsers);

    organizationMemberRepository.batchSave(new ArrayList<>(createOrganizationMembers));

    identitySourceEventRecordRepository.batchSave(records);

    if (Boolean.TRUE.equals(identitySource.getStrategyConfig().getUser().getEmailNotify())) {
      publishMessage(createUsers);
    }
  }

  void modifyUsers(
      List<User> thirdPartyUserList, LocalDateTime eventTime, IdentitySourceEntity identitySource) {

    List<IdentitySourceEventRecordEntity> records = new ArrayList<>();
    List<UserEntity> updateUsers = new ArrayList<>();
    Set<OrganizationMemberEntity> createOrganizationMembers = new HashSet<>();

    Map<String, Set<String>> deleteOrganizationMembers = new HashMap<>();
    Map<UserEntity, Set<OrganizationEntity>> currentUsers = new HashMap<>();
    Map<User, Set<OrganizationEntity>> thirdPartyUsers = new HashMap<>();
    String targetId = identitySource.getStrategyConfig().getOrganization().getTargetId();

    List<UserEntity> existUsernames =
        getByUsernames(thirdPartyUserList.stream().map(User::getUserId).toList());

    List<UserEntity> existEmails =
        getEmails(thirdPartyUserList.stream().map(User::getEmail).toList());

    List<UserEntity> existPhones =
        getPhones(thirdPartyUserList.stream().map(User::getPhone).toList());

    thirdPartyUserList.forEach(thirdPartyUser -> {
      Optional<UserEntity> optional =
          userRepository.findByIdentitySourceIdAndExternalId(
              identitySource.getId(), thirdPartyUser.getUserId());
      if (optional.isPresent()) {
        UserEntity user = optional.get();

        List<OrganizationMemberEntity> organizationMembers =
            organizationMemberRepository.findAllByUserId(user.getId());
        List<String> orgIdList =
            organizationMembers.stream().map(OrganizationMemberEntity::getOrgId).toList();

        List<OrganizationEntity> currentUserOrgList =
            organizationRepository.findByIdentitySourceIdAndIdIn(identitySource.getId(), orgIdList);

        if (orgIdList.contains(targetId)) {
          organizationRepository.findById(targetId).ifPresent(currentUserOrgList::add);
        }
        currentUsers.put(optional.get(), new HashSet<>(currentUserOrgList));

        List<OrganizationEntity> organizationList =
            organizationRepository.findByIdentitySourceIdAndExternalIdIn(
                identitySource.getId(), thirdPartyUser.getDeptIdList());

        if (thirdPartyUser.getDeptIdList().stream()
            .anyMatch(deptId -> deptId.equals(getRootExternalId(identitySource.getProvider())))) {
          organizationRepository.findById(targetId).ifPresent(organizationList::add);
        }
        thirdPartyUsers.put(thirdPartyUser, new HashSet<>(organizationList));
      }
    });
    thirdPartyUsers
        .keySet()
        .forEach(thirdPartyUser ->
            currentUsers
                .keySet()
                .forEach(currentUser -> {
                  if (thirdPartyUser.getUserId().equals(currentUser.getExternalId())) {
                    log.info(
                        Messages.get(
                            "log.synchronizer.event.user_update_processing",
                            thirdPartyUser.getUserId()));

                    String candidateEmail =
                        StringUtils.isEmpty(thirdPartyUser.getEmail())
                            ? null
                            : thirdPartyUser.getEmail();
                    String candidatePhone =
                        StringUtils.isEmpty(thirdPartyUser.getPhone())
                            ? null
                            : thirdPartyUser.getPhone();
                    String candidateFullName =
                        thirdPartyUser.getUserDetail() == null
                            ? currentUser.getFullName()
                            : thirdPartyUser.getUserDetail().getName();

                    if (existUsernames.stream()
                        .anyMatch(user ->
                            !currentUser.getExternalId().equals(user.getExternalId())
                                && currentUser.getUsername().equals(user.getUsername()))) {
                      log.info(
                          Messages.get(
                              "log.synchronizer.user.skip_create_username_exists",
                              currentUser.getExternalId(),
                              currentUser.getUsername()));
                      addRecord(
                          eventTime,
                          identitySource,
                          currentUser.getId(),
                          candidateFullName,
                          records,
                          SyncStatus.FAIL,
                          IdentitySourceObjectType.USER,
                          IdentitySourceActionType.UPDATE,
                          Messages.get(
                              "error.synchronizer.record.username_exists",
                              currentUser.getUsername()));
                      return;
                    }
                    if (StringUtils.isNotBlank(candidateEmail)
                        && existEmails.stream()
                            .anyMatch(user ->
                                !currentUser.getExternalId().equals(user.getExternalId())
                                    && candidateEmail.equals(user.getEmail()))) {
                      log.info(
                          Messages.get(
                              "log.synchronizer.user.skip_create_email_exists",
                              currentUser.getExternalId(),
                              candidateEmail));
                      addRecord(
                          eventTime,
                          identitySource,
                          currentUser.getId(),
                          candidateFullName,
                          records,
                          SyncStatus.FAIL,
                          IdentitySourceObjectType.USER,
                          IdentitySourceActionType.UPDATE,
                          Messages.get(
                              "error.synchronizer.record.email_exists", candidateEmail));
                      return;
                    }
                    if (StringUtils.isNotBlank(candidatePhone)
                        && existPhones.stream()
                            .anyMatch(user ->
                                !currentUser.getExternalId().equals(user.getExternalId())
                                    && candidatePhone.equals(user.getPhone()))) {
                      log.info(
                          Messages.get(
                              "log.synchronizer.user.skip_create_phone_exists",
                              currentUser.getExternalId(),
                              candidatePhone));
                      addRecord(
                          eventTime,
                          identitySource,
                          currentUser.getId(),
                          candidateFullName,
                          records,
                          SyncStatus.FAIL,
                          IdentitySourceObjectType.USER,
                          IdentitySourceActionType.UPDATE,
                          Messages.get(
                              "error.synchronizer.record.phone_exists", candidatePhone));
                      return;
                    }

                    setUpdateUser(thirdPartyUser, currentUser, identitySource);
                    log.info(
                        Messages.get(
                            "log.synchronizer.event.user_updating",
                            thirdPartyUser.getUserId(),
                            currentUser.getUsername(),
                            currentUser.getId(),
                            JsonUtils.writeValueAsString(currentUser)));
                    updateUsers.add(currentUser);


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
                                  "log.synchronizer.event.membership_creating_local",
                                  thirdPartyUser.getUserId(),
                                  currentUser.getUsername(),
                                  currentUser.getId(),
                                  organization.getName(),
                                  organization.getId(),
                                  currentUser.getUsername(),
                                  currentUser.getId()));
                        });

                    currentOrganizations.stream()
                        .filter(item -> !thirdPartyOrganizations.contains(item))
                        .collect(toSet())
                        .forEach(organization -> {
                          Set<String> ids = deleteOrganizationMembers.get(currentUser.getId());
                          log.info(
                              Messages.get(
                                  "log.synchronizer.event.membership_removing_local",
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

                    addRecord(
                        eventTime,
                        identitySource,
                        currentUser.getId(),
                        currentUser.getFullName(),
                        records,
                        SyncStatus.SUCCESS,
                        IdentitySourceObjectType.USER,
                        IdentitySourceActionType.UPDATE,
                        Messages.get("error.synchronizer.record.updated"));
                    log.info(
                        Messages.get(
                            "log.synchronizer.event.user_update_finished",
                            thirdPartyUser.getUserId()));
                  } else {
                    addRecord(
                        eventTime,
                        identitySource,
                        thirdPartyUser.getUserId(),
                        Objects.nonNull(thirdPartyUser.getUserDetail())
                            ? thirdPartyUser.getUserDetail().getName()
                            : null,
                        records,
                        SyncStatus.SKIP,
                        IdentitySourceObjectType.ORGANIZATION,
                        IdentitySourceActionType.UPDATE,
                        Messages.get(
                            "error.synchronizer.record.user_not_exist",
                            Objects.nonNull(thirdPartyUser.getUserDetail())
                                ? thirdPartyUser.getUserDetail().getName()
                                : thirdPartyUser.getUserId()));
                  }
                }));

    userRepository.batchUpdate(updateUsers);

    organizationMemberRepository.batchSave(new ArrayList<>(createOrganizationMembers));

    deleteOrganizationMembers
        .keySet()
        .forEach(user ->
            deleteOrganizationMembers
                .get(user)
                .forEach(organization ->
                    organizationMemberRepository.deleteByOrgIdAndUserId(organization, user)));

    identitySourceEventRecordRepository.batchSave(records);
  }

  void leaveUsers(
      List<String> userIds, LocalDateTime eventTime, IdentitySourceEntity identitySource) {
    List<IdentitySourceEventRecordEntity> records = new ArrayList<>();
    List<UserEntity> list =
        userRepository.findByIdentitySourceIdAndExternalIdIn(identitySource.getId(), userIds);
    List<UserEntity> removeUserList = new ArrayList<>();
    list.forEach(user -> {
      log.info(Messages.get("log.synchronizer.event.user_leave_processing", user));

      removeUserList.add(user);

      addRecord(
          eventTime,
          identitySource,
          user.getId(),
          user.getFullName(),
          records,
          SyncStatus.SUCCESS,
          IdentitySourceObjectType.USER,
          IdentitySourceActionType.DELETE,
          Messages.get("error.synchronizer.record.deleted"));
      log.info(Messages.get("log.synchronizer.event.user_leave_finished", user));
    });

    identitySourceEventRecordRepository.batchSave(records);

    if (!CollectionUtils.isEmpty(removeUserList)) {
      List<String> deleteUserIds = removeUserList.stream().map(IdEntity::getId).toList();

      userRepository.deleteAllById(deleteUserIds);

      userDetailRepository.deleteAllByUserIdIn(deleteUserIds);

      organizationMemberRepository.deleteAllByUserIdIn(deleteUserIds);

      userGroupMemberRepository.deleteAllByUserIdIn(deleteUserIds);
    }
    removeUserList.forEach(user -> terminateSessions(user.getUsername()));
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

  void createOrganizations(
      List<Dept> organizations, LocalDateTime eventTime, IdentitySourceEntity identitySource) {
    List<IdentitySourceEventRecordEntity> records = new ArrayList<>();
    List<OrganizationEntity> createOrganizations = new ArrayList<>();
    organizations.forEach(thirdPartyOrganization -> {
      log.info(
          Messages.get(
              "log.synchronizer.event.dept_create_processing",
              thirdPartyOrganization.getDeptId()));

      Optional<OrganizationEntity> parentOptional;
      if (!thirdPartyOrganization
          .getParentId()
          .equals(getRootExternalId(identitySource.getProvider()))) {
        parentOptional =
            organizationRepository.findByIdentitySourceIdAndExternalId(
                identitySource.getId(), thirdPartyOrganization.getParentId());
      } else {
        String targetId = identitySource.getStrategyConfig().getOrganization().getTargetId();
        parentOptional = organizationRepository.findById(targetId);
      }
      if (parentOptional.isEmpty()) {
        return;
      }
      OrganizationEntity parentOrganization = parentOptional.get();

      if (parentOrganization.getLeaf()) {
        organizationRepository.updateIsLeaf(parentOrganization.getId(), false);
      }

      OrganizationEntity entity = new OrganizationEntity();
      entity.setId(UUID.randomUUID().toString());
      entity.setName(thirdPartyOrganization.getName());
      entity.setCode(RandomStringUtils.secure().nextAlphanumeric(7));
      entity.setType(OrganizationType.DEPARTMENT);
      entity.setParentId(parentOrganization.getId());
      entity.setPath(parentOrganization.getPath() + PATH_SEPARATOR + entity.getId());
      entity.setDisplayPath(
          parentOrganization.getDisplayPath() + PATH_SEPARATOR + entity.getName());
      entity.setExternalId(thirdPartyOrganization.getDeptId());
      entity.setOrder(thirdPartyOrganization.getOrder());
      entity.setIdentitySourceId(identitySource.getId());
      entity.setDataOrigin(getDataOrigin(identitySource.getProvider()).getType());
      entity.setLeaf(true);
      entity.setEnabled(true);

      entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setCreateTime(LocalDateTime.now());
      entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setUpdateTime(LocalDateTime.now());
      createOrganizations.add(entity);

      addRecord(
          eventTime,
          identitySource,
          entity.getId(),
          entity.getName(),
          records,
          SyncStatus.SUCCESS,
          IdentitySourceObjectType.ORGANIZATION,
          IdentitySourceActionType.INSERT,
          Messages.get("error.synchronizer.record.created"));
      log.info(
          Messages.get(
              "log.synchronizer.event.dept_create_finished",
              thirdPartyOrganization.getDeptId()));
    });

    organizationRepository.batchSave(createOrganizations);

    identitySourceEventRecordRepository.batchSave(records);
  }

  void modifyOrganizations(
      List<Dept> organizations, LocalDateTime eventTime, IdentitySourceEntity identitySource) {
    List<IdentitySourceEventRecordEntity> records = new ArrayList<>();
    List<OrganizationEntity> updateOrganizations = new ArrayList<>();

    List<OrganizationEntity> list =
        organizationRepository.findByIdentitySourceIdAndExternalIdIn(
            identitySource.getId(), organizations.stream().map(Dept::getDeptId).toList());
    list.forEach(current ->
        organizations.forEach(threeParty -> {
          if (current.getExternalId().equals(threeParty.getDeptId())) {

            Optional<OrganizationEntity> parentOptional;
            if (!threeParty.getParentId().equals(getRootExternalId(identitySource.getProvider()))) {
              parentOptional =
                  organizationRepository.findByIdentitySourceIdAndExternalId(
                      identitySource.getId(), threeParty.getParentId());
            } else {
              String targetId = identitySource.getStrategyConfig().getOrganization().getTargetId();
              parentOptional = organizationRepository.findById(targetId);
            }
            if (parentOptional.isEmpty()) {
              return;
            }

            OrganizationEntity parentOrganization = parentOptional.get();
            if (!StringUtils.equals(parentOrganization.getId(), current.getParentId())
                || !StringUtils.equals(current.getName(), threeParty.getName())) {
              current.setParentId(parentOrganization.getId());
              current.setPath(parentOrganization.getPath() + PATH_SEPARATOR + current.getId());
              current.setDisplayPath(
                  parentOrganization.getDisplayPath() + PATH_SEPARATOR + threeParty.getName());

              updateOrganizations.addAll(processSubOrganizations(current));

              List<OrganizationEntity> subOrganizations =
                  organizationRepository.findByParentId(parentOrganization.getId());
              if (subOrganizations.stream()
                  .map(i -> i.getId().equals(current.getId()))
                  .findAny()
                  .isEmpty()) {
                organizationRepository.updateIsLeaf(parentOrganization.getId(), true);
              }
            }
            if (parentOrganization.getLeaf()) {
              organizationRepository.updateIsLeaf(parentOrganization.getId(), false);
            }

            current.setName(threeParty.getName());
            current.setOrder(threeParty.getOrder());
            updateOrganizations.add(current);

            addRecord(
                eventTime,
                identitySource,
                current.getId(),
                current.getName(),
                records,
                SyncStatus.SUCCESS,
                IdentitySourceObjectType.ORGANIZATION,
                IdentitySourceActionType.UPDATE,
                Messages.get("error.synchronizer.record.updated"));
          } else {
            addRecord(
                eventTime,
                identitySource,
                current.getId(),
                current.getName(),
                records,
                SyncStatus.SKIP,
                IdentitySourceObjectType.ORGANIZATION,
                IdentitySourceActionType.UPDATE,
                Messages.get(
                    "error.synchronizer.record.department_not_exist", threeParty.getName()));
          }
        }));

    organizationRepository.batchUpdate(updateOrganizations);

    identitySourceEventRecordRepository.batchSave(records);
  }

  void removeOrganizations(
      List<String> organizationIds, LocalDateTime eventTime, IdentitySourceEntity identitySource) {
    List<IdentitySourceEventRecordEntity> records = new ArrayList<>();
    List<OrganizationEntity> list =
        organizationRepository.findByIdentitySourceIdAndExternalIdIn(
            identitySource.getId(), organizationIds);
    list.forEach(organization -> {
      log.info(Messages.get("log.synchronizer.event.dept_delete_processing", organization.getId()));
      IdentitySourceEventRecordEntity record = new IdentitySourceEventRecordEntity();
      record.setObjectId(organization.getId());
      record.setIdentitySourceId(identitySource.getId());
      record.setObjectName(organization.getName());
      record.setObjectType(IdentitySourceObjectType.ORGANIZATION);
      record.setActionType(IdentitySourceActionType.DELETE);
      record.setEventTime(eventTime);
      record.setStatus(SyncStatus.SUCCESS);

      record.setId(UUID.randomUUID().toString());
      record.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
      record.setCreateTime(LocalDateTime.now());
      record.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
      record.setUpdateTime(LocalDateTime.now());
      records.add(record);
      log.info(Messages.get("log.synchronizer.event.dept_delete_finished", organization.getId()));
    });

    Set<String> organizationEntityIds =
        list.stream().map(OrganizationEntity::getId).collect(Collectors.toSet());
    deleteOrganizationReferences(organizationEntityIds);
    organizationRepository.deleteAllById(organizationEntityIds);

    identitySourceEventRecordRepository.batchSave(records);
  }

  private List<OrganizationEntity> processSubOrganizations(OrganizationEntity parent) {
    List<OrganizationEntity> list = new ArrayList<>();

    List<OrganizationEntity> subOrganizations =
        organizationRepository.findByParentId(parent.getId());
    subOrganizations.forEach(sub -> {
      sub.setParentId(parent.getId());
      sub.setPath(parent.getPath() + PATH_SEPARATOR + sub.getId());
      sub.setDisplayPath(parent.getDisplayPath() + PATH_SEPARATOR + sub.getName());
      list.add(sub);
      list.addAll(processSubOrganizations(sub));
    });
    return list;
  }

  private void deleteOrganizationReferences(Collection<String> organizationEntityIds) {
    if (organizationEntityIds.isEmpty()) {
      return;
    }
    organizationMemberRepository.deleteAllByOrgIdIn(organizationEntityIds);
    appAccessPolicyRepository.deleteAllBySubjectIdInAndSubjectType(
        organizationEntityIds, AppPolicySubjectType.ORGANIZATION);
  }

  private static void addRecord(
      LocalDateTime eventTime,
      IdentitySourceEntity identitySource,
      String id,
      String name,
      List<IdentitySourceEventRecordEntity> records,
      SyncStatus status,
      IdentitySourceObjectType objectType,
      IdentitySourceActionType actionType,
      String desc) {

    IdentitySourceEventRecordEntity record = new IdentitySourceEventRecordEntity();
    record.setObjectId(id);
    record.setIdentitySourceId(identitySource.getId());
    record.setObjectName(name);
    record.setObjectType(objectType);
    record.setActionType(actionType);
    record.setEventTime(eventTime);
    record.setStatus(status);

    record.setId(UUID.randomUUID().toString());
    record.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
    record.setCreateTime(LocalDateTime.now());
    record.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
    record.setUpdateTime(LocalDateTime.now());
    record.setDesc(desc);
    records.add(record);
  }

  protected List<UserEntity> getPhones(List<String> userPhonelist) {
    return userRepository.findAllByPhoneIn(userPhonelist);
  }

  protected List<UserEntity> getEmails(List<String> userEmialList) {
    return userRepository.findAllByEmailIn(userEmialList);
  }

  protected List<UserEntity> getByUsernames(List<String> userNameList) {
    return userRepository.findAllByUsernameIn(userNameList);
  }

  private final UserRepository userRepository;

  private final OrganizationRepository organizationRepository;

  private final OrganizationMemberRepository organizationMemberRepository;

  private final AppAccessPolicyRepository appAccessPolicyRepository;

  private final IdentitySourceEventRecordRepository identitySourceEventRecordRepository;

  private final UserDetailRepository userDetailRepository;

  private final UserGroupMemberRepository userGroupMemberRepository;

  private final ObjectProvider<SessionRegistry> sessionRegistryProvider;

  private final ObjectProvider<SsoSessionManager> ssoSessionManagerProvider;

  public DefaultIdentitySourceEventPostProcessor(
      MailMsgEventPublish mailMsgEventPublish,
      PasswordEncoder passwordEncoder,
      PasswordGenerator passwordGenerator,
      TransactionDefinition transactionDefinition,
      PlatformTransactionManager platformTransactionManager,
      EntityManager entityManager,
      IdentitySourceRepository identitySourceRepository,
      IdentitySourceSyncHistoryRepository identitySourceSyncHistoryRepository,
      IdentitySourceSyncRecordRepository identitySourceSyncRecordRepository,
      UserRepository userRepository,
      OrganizationRepository organizationRepository,
      OrganizationMemberRepository organizationMemberRepository,
      AppAccessPolicyRepository appAccessPolicyRepository,
      IdentitySourceEventRecordRepository identitySourceEventRecordRepository,
      Storage storage,
      UserDetailRepository userDetailRepository,
      UserGroupMemberRepository userGroupMemberRepository,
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
    this.organizationRepository = organizationRepository;
    this.organizationMemberRepository = organizationMemberRepository;
    this.appAccessPolicyRepository = appAccessPolicyRepository;
    this.identitySourceEventRecordRepository = identitySourceEventRecordRepository;
    this.userDetailRepository = userDetailRepository;
    this.userGroupMemberRepository = userGroupMemberRepository;
    this.sessionRegistryProvider = sessionRegistryProvider;
    this.ssoSessionManagerProvider = ssoSessionManagerProvider;
  }
}
