package cn.tolim.brainid.synchronizer.processor;

import static cn.tolim.brainid.communal.constant.AccountConstants.ROOT_DEPT_ID;
import static cn.tolim.brainid.support.constant.BrainIdConstants.*;
import static java.util.stream.Collectors.toList;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncHistoryEntity;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceSyncRecordEntity;
import cn.tolim.brainid.communal.entity.identitysource.config.StrategyConfig;
import cn.tolim.brainid.communal.enums.SyncStatus;
import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.communal.enums.account.OrganizationType;
import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceActionType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceObjectType;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncHistoryRepository;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceSyncRecordRepository;
import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.identitysource.core.domain.Dept;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncDeptPostProcessor;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.base.IdEntity;
import cn.tolim.brainid.support.security.password.PasswordGenerator;
import cn.tolim.brainid.support.util.JsonUtils;
import jakarta.persistence.EntityManager;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.RandomStringUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StopWatch;

@SuppressWarnings("DuplicatedCode")
@Slf4j
@Component
public class DefaultIdentitySourceDeptPostProcessor extends AbstractIdentitySourcePostProcessor
    implements IdentitySourceSyncDeptPostProcessor {

  @Override
  public void process(
      String batch,
      String identitySourceId,
      List<Dept> deptList,
      LocalDateTime startTime,
      TriggerType triggerType) {

    IdentitySourceSyncHistoryEntity history = new IdentitySourceSyncHistoryEntity();
    history.setBatch(batch);
    history.setIdentitySourceId(identitySourceId);
    history.setStartTime(startTime);
    history.setObjectType(IdentitySourceObjectType.ORGANIZATION);
    history.setTriggerType(triggerType);
    history.setStatus(SyncStatus.PENDING);
    identitySourceSyncHistoryRepository.save(history);

    TransactionStatus transactionStatus =
        platformTransactionManager.getTransaction(transactionDefinition);
    try {
      StopWatch stopWatch = new StopWatch();
      stopWatch.start();
      log.info(Messages.get("log.synchronizer.organization.processing"));
      IdentitySourceEntity identitySource = getIdentitySource(identitySourceId);
      StrategyConfig strategyConfig = getStrategyConfig(identitySourceId);

      deptList =
          deptList.stream()
              .filter(
                  item -> !getRootExternalId(identitySource.getProvider()).equals(item.getDeptId()))
              .collect(toList());
      Statistics statistics = new Statistics();

      rootOrganizationHandler(identitySource, deptList, strategyConfig, statistics);

      childrenOrganizationHandler(identitySource, deptList, strategyConfig, statistics);
      stopWatch.stop();
      log.info(
          Messages.get(
              "log.synchronizer.organization.process_finished", stopWatch.getTotalTimeMillis()));

      history.setUpdatedCount(statistics.getUpdateOrganizations().size());
      history.setCreatedCount(statistics.getCreateOrganizations().size());
      history.setSkippedCount(statistics.getSkipOrganizations().size());
      history.setDeletedCount(statistics.getDeleteOrganizations().size());
      history.setEndTime(LocalDateTime.now());
      history.setStatus(SyncStatus.SUCCESS);
      identitySourceSyncHistoryRepository.save(history);

      saveSyncHistoryRecord(history.getId(), statistics);

      platformTransactionManager.commit(transactionStatus);
    } catch (Exception e) {
      log.error(Messages.get("log.synchronizer.organization.process_failed"), e);
      platformTransactionManager.rollback(transactionStatus);

      history.setEndTime(LocalDateTime.now());
      history.setStatus(SyncStatus.FAIL);
      identitySourceSyncHistoryRepository.save(history);
    }
  }

  private void rootOrganizationHandler(
      IdentitySourceEntity identitySource,
      List<Dept> deptList,
      StrategyConfig strategyConfig,
      Statistics statistics) {

    if (Objects.isNull(strategyConfig.getOrganization())
        || StringUtils.isBlank(strategyConfig.getOrganization().getTargetId())) {

      String targetId = String.valueOf(UUID.randomUUID().toString());
      OrganizationEntity entity =
          createRootOrganization(targetId, identitySource, CollectionUtils.isEmpty(deptList));
      statistics.getCreateOrganizations().add(entity);

      StrategyConfig.Organization organization = new StrategyConfig.Organization();
      organization.setTargetId(targetId);
      strategyConfig.setOrganization(organization);
      identitySourceRepository.updateStrategyConfig(
          identitySource.getId(), JsonUtils.writeValueAsString(strategyConfig));
      return;
    }

    String targetId = strategyConfig.getOrganization().getTargetId();
    Optional<OrganizationEntity> optional = organizationRepository.findById(targetId);
    if (optional.isEmpty()) {
      OrganizationEntity entity =
          createRootOrganization(targetId, identitySource, CollectionUtils.isEmpty(deptList));
      statistics.getCreateOrganizations().add(entity);
      return;
    }

    OrganizationEntity entity = optional.get();

    if (BooleanUtils.compare(entity.getLeaf(), CollectionUtils.isEmpty(deptList)) != 0
        || !StringUtils.equals(
            entity.getExternalId(), getRootExternalId(identitySource.getProvider()))) {
      entity.setLeaf(CollectionUtils.isEmpty(deptList));
      entity.setExternalId(getRootExternalId(identitySource.getProvider()));
      statistics.getUpdateOrganizations().add(entity);
      organizationRepository.save(entity);
    }
  }

  private void childrenOrganizationHandler(
      IdentitySourceEntity identitySource,
      List<Dept> deptList,
      StrategyConfig strategyConfig,
      Statistics statistics) {

    Set<OrganizationEntity> createSet = new LinkedHashSet<>(), updateSet = new LinkedHashSet<>();
    Set<SkipOrganization> skipSet = new LinkedHashSet<>();

    List<OrganizationEntity> list =
        organizationRepository.findByIdentitySourceId(identitySource.getId());
    Optional<OrganizationEntity> optional =
        organizationRepository.findById(strategyConfig.getOrganization().getTargetId());
    if (optional.isEmpty()) {
      log.error(Messages.get("error.synchronizer.organization.parent_missing"));
      throw new RuntimeException(Messages.get("error.synchronizer.organization.parent_missing"));
    }

    Set<Modal> modals = buildModal(deptList, list);

    buildEntity(optional.get(), identitySource.getId(), modals, createSet, updateSet, skipSet);
    entityManager.clear();

    if (!CollectionUtils.isEmpty(createSet)) {
      organizationRepository.batchSave(new ArrayList<>(createSet));
      statistics.getCreateOrganizations().addAll(createSet);
    }

    if (!CollectionUtils.isEmpty(updateSet)) {
      organizationRepository.batchUpdate(new ArrayList<>(updateSet));
      statistics.getUpdateOrganizations().addAll(updateSet);
    }

    List<String> thirdPartyDeptIds = getDeptIds(deptList);

    Set<OrganizationEntity> deleteOrganizations =
        list.stream()
            .filter(item -> !thirdPartyDeptIds.contains(item.getExternalId()))
            .collect(Collectors.toSet());
    deleteOrganizations =
        deleteOrganizations.stream()
            .filter(i -> !i.getExternalId().equals(getRootExternalId(identitySource.getProvider())))
            .collect(Collectors.toSet());
    if (!CollectionUtils.isEmpty(deleteOrganizations)) {
      List<String> deleteOrganizationIds =
          deleteOrganizations.stream().map(IdEntity::getId).collect(toList());
      organizationMemberRepository.deleteAllByOrgIdIn(deleteOrganizationIds);
      appAccessPolicyRepository.deleteAllBySubjectIdInAndSubjectType(
          deleteOrganizationIds, AppPolicySubjectType.ORGANIZATION);
      organizationRepository.deleteAllById(deleteOrganizationIds);
      statistics.getDeleteOrganizations().addAll(deleteOrganizations);
    }

    statistics.getSkipOrganizations().addAll(skipSet);
  }

  private List<String> getDeptIds(List<Dept> deptList) {
    List<String> ids = deptList.stream().map(Dept::getDeptId).distinct().collect(toList());
    deptList.forEach(item -> {
      if (!CollectionUtils.isEmpty(item.getChildren())) {
        List<String> deptIds = getDeptIds(item.getChildren());
        ids.addAll(deptIds);
      }
    });
    return ids;
  }

  private void buildEntity(
      OrganizationEntity parent,
      String identitySourceId,
      Set<Modal> modals,
      Set<OrganizationEntity> createSet,
      Set<OrganizationEntity> updateSet,
      Set<SkipOrganization> skipSet) {
    for (Modal modal : modals) {
      Dept thirdParty = modal.getThirdParty();
      Set<Modal> children = modal.getChildren();
      IdentitySourceEntity identitySource = getIdentitySource(identitySourceId);

      if (modal.isNew()) {
        OrganizationEntity entity = new OrganizationEntity();
        entity.setId(String.valueOf(UUID.randomUUID().toString()));
        entity.setName(thirdParty.getName());
        entity.setCode(RandomStringUtils.secure().nextAlphanumeric(7));
        entity.setType(OrganizationType.DEPARTMENT);
        entity.setParentId(parent.getId());
        entity.setPath(parent.getPath() + PATH_SEPARATOR + entity.getId());
        entity.setDisplayPath(parent.getDisplayPath() + PATH_SEPARATOR + entity.getName());
        entity.setExternalId(thirdParty.getDeptId());
        entity.setDataOrigin(getDataOrigin(identitySource.getProvider()).getType());
        entity.setIdentitySourceId(identitySourceId);
        entity.setLeaf(CollectionUtils.isEmpty(children));
        entity.setEnabled(Boolean.TRUE);
        entity.setOrder(thirdParty.getOrder());
        entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
        entity.setUpdateTime(LocalDateTime.now());
        createSet.add(entity);

        if (!CollectionUtils.isEmpty(children)) {
          buildEntity(entity, identitySourceId, children, createSet, updateSet, skipSet);
        }
      } else {
        OrganizationEntity current = modal.getCurrent();

        if (!equalsOrganization(modal, parent)) {
          current.setName(thirdParty.getName());
          current.setOrder(thirdParty.getOrder());
          current.setParentId(parent.getId());
          current.setPath(parent.getPath() + PATH_SEPARATOR + current.getId());
          current.setDisplayPath(parent.getDisplayPath() + PATH_SEPARATOR + thirdParty.getName());
          current.setExternalId(thirdParty.getDeptId());
          current.setLeaf(CollectionUtils.isEmpty(children));
          current.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
          current.setUpdateTime(LocalDateTime.now());
          updateSet.add(current);
        } else {
          skipSet.add(
              SkipOrganization.builder()
                  .organization(current)
                  .actionType(IdentitySourceActionType.UPDATE)
                  .reason(Messages.get("error.synchronizer.record.organization_consistent"))
                  .build());
        }

        if (!CollectionUtils.isEmpty(children)) {
          buildEntity(current, identitySourceId, children, createSet, updateSet, skipSet);
        }
      }
    }
  }

  private Boolean equalsOrganization(Modal modal, OrganizationEntity parent) {
    Dept thirdParty = modal.getThirdParty();
    OrganizationEntity current = modal.getCurrent();

    return StringUtils.equals(thirdParty.getName(), current.getName())
        && StringUtils.equals(parent.getId(), current.getParentId())
        && StringUtils.equals(
            parent.getPath() + PATH_SEPARATOR + current.getId(), current.getPath())
        && StringUtils.equals(
            parent.getDisplayPath() + PATH_SEPARATOR + thirdParty.getName(),
            current.getDisplayPath())
        && Objects.equals(CollectionUtils.isEmpty(modal.getChildren()), current.getLeaf())
        && Objects.equals(thirdParty.getOrder(), current.getOrder());
  }

  private Set<Modal> buildModal(List<Dept> deptList, List<OrganizationEntity> list) {
    if (Objects.isNull(deptList)) {
      return Collections.emptySet();
    }
    Set<Modal> modals = new LinkedHashSet<>();

    Map<String, OrganizationEntity> map = new HashMap<>(16);
    list.forEach(dept -> map.put(dept.getExternalId(), dept));
    for (Dept dept : deptList) {
      if (map.containsKey(dept.getDeptId())) {
        Modal modal = new Modal();
        modal.setCurrent(map.get(dept.getDeptId()));
        modal.setThirdParty(dept);
        modal.setChildren(buildModal(dept.getChildren(), list));
        modals.add(modal);
        continue;
      }
      Modal modal = new Modal();
      modal.setThirdParty(dept);
      modal.setChildren(buildModal(dept.getChildren(), list));
      modals.add(modal);
    }
    return modals;
  }

  private OrganizationEntity createRootOrganization(
      String id, IdentitySourceEntity identitySource, Boolean isLeaf) {

    entityManager
        .createNativeQuery(
            "INSERT INTO brainid_organization (id_, code_, name_, parent_id, is_leaf, external_id,"
                + " data_origin, type_, is_enabled, path_, display_path,"
                + " identity_source_id,create_by,update_by,is_deleted) VALUES"
                + " (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)")
        .setParameter(1, id)
        .setParameter(2, RandomStringUtils.secure().nextAlphanumeric(7))
        .setParameter(3, identitySource.getName())
        .setParameter(4, ROOT_DEPT_ID)
        .setParameter(5, isLeaf)
        .setParameter(6, getRootExternalId(identitySource.getProvider()))
        .setParameter(7, getDataOrigin(identitySource.getProvider()).getType())
        .setParameter(8, OrganizationType.DEPARTMENT.getCode())
        .setParameter(9, Boolean.TRUE)
        .setParameter(10, PATH_SEPARATOR + ROOT_DEPT_ID + PATH_SEPARATOR + id)
        .setParameter(
            11, PATH_SEPARATOR + ROOT_DEPT_NAME + PATH_SEPARATOR + identitySource.getName())
        .setParameter(12, identitySource.getId())
        .setParameter(13, SYSTEM_DEFAULT_USER_NAME)
        .setParameter(14, SYSTEM_DEFAULT_USER_NAME)
        .setParameter(15, false)
        .executeUpdate();

    return organizationRepository.findById(id).orElse(null);
  }

  private void saveSyncHistoryRecord(String historyId, Statistics statistics) {

    saveCreateOrganizationsRecord(historyId, statistics.getCreateOrganizations());

    saveUpdateOrganizationsRecord(historyId, statistics.getUpdateOrganizations());

    saveDeleteOrganizationsRecord(historyId, statistics.getDeleteOrganizations());

    saveSkipOrganizationsRecord(historyId, statistics.getSkipOrganizations());
  }

  private void saveCreateOrganizationsRecord(
      String historyId, Set<OrganizationEntity> createOrganizations) {
    List<IdentitySourceSyncRecordEntity> list = new ArrayList<>();
    createOrganizations.forEach(user -> {
      IdentitySourceSyncRecordEntity entity = new IdentitySourceSyncRecordEntity();
      entity.setId(UUID.randomUUID().toString());
      entity.setSyncHistoryId(historyId);
      entity.setStatus(SyncStatus.SUCCESS);
      entity.setObjectType(IdentitySourceObjectType.ORGANIZATION);
      entity.setObjectId(user.getId());
      entity.setObjectName(user.getName());
      entity.setActionType(IdentitySourceActionType.INSERT);

      entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setCreateTime(LocalDateTime.now());
      entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setUpdateTime(LocalDateTime.now());
      list.add(entity);
    });

    identitySourceSyncRecordRepository.batchSave(list);
  }

  private void saveUpdateOrganizationsRecord(
      String historyId, Set<OrganizationEntity> updateOrganizations) {
    List<IdentitySourceSyncRecordEntity> list = new ArrayList<>();
    updateOrganizations.forEach(user -> {
      IdentitySourceSyncRecordEntity entity = new IdentitySourceSyncRecordEntity();
      entity.setId(UUID.randomUUID().toString());
      entity.setSyncHistoryId(historyId);
      entity.setStatus(SyncStatus.SUCCESS);
      entity.setObjectType(IdentitySourceObjectType.ORGANIZATION);
      entity.setObjectId(user.getId());
      entity.setObjectName(user.getName());
      entity.setActionType(IdentitySourceActionType.UPDATE);

      entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setCreateTime(LocalDateTime.now());
      entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setUpdateTime(LocalDateTime.now());
      list.add(entity);
    });

    identitySourceSyncRecordRepository.batchSave(list);
  }

  private void saveDeleteOrganizationsRecord(
      String historyId, Set<OrganizationEntity> deleteOrganizations) {
    List<IdentitySourceSyncRecordEntity> list = new ArrayList<>();
    deleteOrganizations.forEach(user -> {
      IdentitySourceSyncRecordEntity entity = new IdentitySourceSyncRecordEntity();
      entity.setId(UUID.randomUUID().toString());
      entity.setSyncHistoryId(historyId);
      entity.setStatus(SyncStatus.SUCCESS);
      entity.setObjectType(IdentitySourceObjectType.ORGANIZATION);
      entity.setObjectId(user.getId());
      entity.setObjectName(user.getName());
      entity.setActionType(IdentitySourceActionType.DELETE);

      entity.setCreateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setCreateTime(LocalDateTime.now());
      entity.setUpdateBy(SYSTEM_DEFAULT_USER_NAME);
      entity.setUpdateTime(LocalDateTime.now());
      list.add(entity);
    });

    identitySourceSyncRecordRepository.batchSave(list);
  }

  private void saveSkipOrganizationsRecord(
      String historyId, Set<SkipOrganization> skipOrganizations) {
    List<IdentitySourceSyncRecordEntity> list = new ArrayList<>();
    skipOrganizations.forEach(skipUser -> {
      OrganizationEntity organization = skipUser.getOrganization();
      IdentitySourceSyncRecordEntity entity = new IdentitySourceSyncRecordEntity();
      entity.setId(UUID.randomUUID().toString());
      entity.setSyncHistoryId(historyId);
      entity.setStatus(SyncStatus.SKIP);
      entity.setObjectType(IdentitySourceObjectType.ORGANIZATION);
      entity.setObjectId(organization.getId());
      entity.setObjectName(organization.getName());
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

  @Data
  public static class Modal implements Serializable {

    private OrganizationEntity current;

    private Dept thirdParty;

    private Set<Modal> children;

    public Boolean isNew() {
      return Objects.isNull(current);
    }
  }

  @Data
  public static class Statistics implements Serializable {

    @Serial private static final long serialVersionUID = 7025078516116020630L;

    private Set<OrganizationEntity> createOrganizations;

    private Set<OrganizationEntity> updateOrganizations;

    private Set<OrganizationEntity> deleteOrganizations;

    private Set<SkipOrganization> skipOrganizations;

    public Statistics() {
      this.setUpdateOrganizations(new LinkedHashSet<>());
      this.setSkipOrganizations(new LinkedHashSet<>());
      this.setCreateOrganizations(new LinkedHashSet<>());
      this.setDeleteOrganizations(new LinkedHashSet<>());
    }
  }

  @Data
  @Builder
  private static class SkipOrganization {

    private OrganizationEntity organization;
    private IdentitySourceActionType actionType;
    private String reason;
  }

  private final EntityManager entityManager;

  private final IdentitySourceRepository identitySourceRepository;

  private final OrganizationRepository organizationRepository;

  private final OrganizationMemberRepository organizationMemberRepository;

  private final AppAccessPolicyRepository appAccessPolicyRepository;

  public DefaultIdentitySourceDeptPostProcessor(
      MailMsgEventPublish mailMsgEventPublish,
      PasswordEncoder passwordEncoder,
      PasswordGenerator passwordGenerator,
      TransactionDefinition transactionDefinition,
      PlatformTransactionManager platformTransactionManager,
      EntityManager entityManager,
      IdentitySourceRepository identitySourceRepository,
      OrganizationRepository organizationRepository,
      OrganizationMemberRepository organizationMemberRepository,
      AppAccessPolicyRepository appAccessPolicyRepository,
      IdentitySourceSyncHistoryRepository identitySourceSyncHistoryRepository,
      IdentitySourceSyncRecordRepository identitySourceSyncRecordRepository,
      Storage storage) {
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
    this.entityManager = entityManager;
    this.identitySourceRepository = identitySourceRepository;
    this.organizationRepository = organizationRepository;
    this.organizationMemberRepository = organizationMemberRepository;
    this.appAccessPolicyRepository = appAccessPolicyRepository;
  }
}
