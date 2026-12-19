package cn.tolim.brainid.mgt.service.app.impl;

import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.application.core.ApplicationService;
import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.AppGroupAssociationEntity;
import cn.tolim.brainid.communal.enums.app.OpenApiScope;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.mgt.converter.app.AppConverter;
import cn.tolim.brainid.mgt.pojo.result.app.AppCreateResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppGetResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppCreateParam;
import cn.tolim.brainid.mgt.pojo.update.app.AppSaveConfigParam;
import cn.tolim.brainid.mgt.pojo.update.app.AppUpdateParam;
import cn.tolim.brainid.mgt.service.app.AppService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.util.BeanUtils;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

@Service
@Slf4j
@AllArgsConstructor
public class AppServiceImpl implements AppService {

  @Override
  public Page<AppListResult> getAppList(
      PageModel pageModel, cn.tolim.brainid.mgt.pojo.query.app.AppQuery query) {

    Specification<AppEntity> specification =
        appConverter.queryAppListParamConvertToSpecification(query);

    PageRequest request =
        PageRequest.of(
            pageModel.getCurrent(),
            pageModel.getPageSize(),
            Sort.by(Sort.Direction.DESC, LAST_MODIFIED_TIME));

    org.springframework.data.domain.Page<AppEntity> list =
        appRepository.findAll(specification, request);
    return appConverter.entityConvertToAppListResult(list);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public AppCreateResult createApp(AppCreateParam param) {
    ApplicationService applicationService =
        applicationServiceLoader.getApplicationService(param.getTemplate());
    String appId;
    if (!CollectionUtils.isEmpty(param.getGroupIds())) {
      appId =
          applicationService.create(
              param.getName(), param.getIcon(), param.getRemark(), param.getGroupIds());
    } else {
      appId = applicationService.create(param.getName(), param.getIcon(), param.getRemark());
    }
    AuditContext.setTarget(
        Target.builder().id(appId).name(param.getName()).type(TargetType.APPLICATION).build());
    return new AppCreateResult(appId);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public boolean updateApp(AppUpdateParam param) {
    AppEntity app = appRequireNonNull(param.getId());
    validateOpenApiScopes(param.getOpenApiScopes());
    AppEntity entity = appConverter.appUpdateParamConverterToEntity(param);
    BeanUtils.merge(entity, app, LAST_MODIFIED_TIME, LAST_MODIFIED_BY);
    appRepository.save(app);

    List<AppGroupAssociationEntity> list = appGroupAssociationRepository.findByApp(app);

    List<String> groupIds = param.getGroupIds();
    if (groupIds != null) {
      List<String> addGroupIds =
          groupIds.stream()
              .distinct()
              .filter(id -> list.stream().noneMatch(i -> id.equals(i.getGroupId())))
              .toList();
      addGroupIds.forEach(groupId -> {
        AppGroupAssociationEntity association = new AppGroupAssociationEntity();
        association.setApp(app);
        association.setGroupId(String.valueOf(groupId));
        appGroupAssociationRepository.save(association);
      });

      List<String> deleteGroupIds =
          list.stream().map(AppGroupAssociationEntity::getGroupId).toList().stream()
              .distinct()
              .filter(id -> groupIds.stream().noneMatch(id::equals))
              .toList();
      deleteGroupIds.forEach(
          groupId ->
              appGroupAssociationRepository.deleteByGroupIdAndAppId(groupId, entity.getId()));
    }
    AuditContext.setTarget(
        Target.builder()
            .id(param.getId())
            .name(param.getName())
            .type(TargetType.APPLICATION)
            .build());
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public boolean deleteApp(String id) {
    AppEntity app = appRequireNonNull(id);
    applicationServiceLoader.getApplicationService(app.getTemplate()).delete(id);
    appGroupAssociationRepository.deleteByApp(app);
    AuditContext.setTarget(
        Target.builder().id(id).name(app.getName()).type(TargetType.APPLICATION).build());
    return true;
  }

  @Override
  public AppGetResult getApp(String id) {
    Optional<AppEntity> optional = appRepository.findById(id);
    if (optional.isPresent()) {
      AppEntity entity = optional.get();
      List<String> groupIds = appGroupAssociationRepository.findGroupIdByAppId(id);
      return appConverter.entityConvertToAppResult(entity, groupIds);
    }
    return null;
  }

  @Override
  public Boolean enableApp(String id) {
    AppEntity appEntity = appRequireNonNull(id);
    Integer count = appRepository.updateAppStatus(id, Boolean.TRUE);
    AuditContext.setTarget(
        Target.builder().id(id).name(appEntity.getName()).type(TargetType.APPLICATION).build());
    return count > 0;
  }

  @Override
  public Boolean disableApp(String id) {
    AppEntity appEntity = appRequireNonNull(id);
    Integer count = appRepository.updateAppStatus(id, Boolean.FALSE);
    AuditContext.setTarget(
        Target.builder().id(id).name(appEntity.getName()).type(TargetType.APPLICATION).build());
    return count > 0;
  }

  @Override
  public Boolean saveAppConfig(AppSaveConfigParam param) {
    ApplicationService applicationService =
        applicationServiceLoader.getApplicationService(param.getTemplate());
    applicationService.saveConfig(param.getId(), param.getConfig());
    AuditContext.setTarget(
        Target.builder().id(param.getId()).name("").type(TargetType.APPLICATION).build());
    return true;
  }

  @Override
  public Object getAppConfig(String appId) {
    Optional<AppEntity> optional = appRepository.findById(appId);
    if (optional.isPresent()) {
      ApplicationService applicationService =
          applicationServiceLoader.getApplicationService(optional.get().getTemplate());
      return applicationService.getConfig(appId);
    }
    throw new AppNotExistException();
  }

  private AppEntity appRequireNonNull(String id) {
    Optional<AppEntity> optional = appRepository.findById(id);
    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.app.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    return optional.get();
  }

  private void validateOpenApiScopes(Set<String> openApiScopes) {
    if (Objects.isNull(openApiScopes)) {
      return;
    }
    for (String scope : openApiScopes) {
      if (!OpenApiScope.isValidCode(scope)) {
        throw new BrainIdException(
            Messages.get("error.mgt.app.invalid_open_api_scope", scope));
      }
    }
  }

  private final ApplicationServiceLoader applicationServiceLoader;

  private final AppRepository appRepository;

  private final AppConverter appConverter;

  private final AppGroupAssociationRepository appGroupAssociationRepository;
}
