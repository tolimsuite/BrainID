package cn.tolim.brainid.mgt.service.app.impl;

import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.AppGroupEntity;
import cn.tolim.brainid.communal.entity.app.po.AppGroupPO;
import cn.tolim.brainid.communal.entity.app.query.AppGroupAssociationListQueryParam;
import cn.tolim.brainid.communal.entity.app.query.AppGroupQueryParam;
import cn.tolim.brainid.communal.enums.CheckValidityType;
import cn.tolim.brainid.communal.enums.app.AppGroupType;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupRepository;
import cn.tolim.brainid.mgt.converter.app.AppConverter;
import cn.tolim.brainid.mgt.converter.app.AppGroupConverter;
import cn.tolim.brainid.mgt.pojo.query.app.AppGroupAssociationListQuery;
import cn.tolim.brainid.mgt.pojo.query.app.AppGroupListQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppGroupGetResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppGroupListResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppGroupCreateParam;
import cn.tolim.brainid.mgt.pojo.update.app.AppGroupUpdateParam;
import cn.tolim.brainid.mgt.service.app.AppGroupService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.exception.InfoValidityFailException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.util.BeanUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@AllArgsConstructor
public class AppGroupServiceImpl implements AppGroupService {

  @Override
  public Page<AppGroupListResult> getAppGroupList(PageModel pageModel, AppGroupListQuery query) {
    AppGroupQueryParam param = appGroupConverter.appGroupQueryToQueryParam(query);

    org.springframework.data.domain.Page<AppGroupPO> list =
        appGroupRepository.getAppGroupList(
            param, PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize()));
    return appGroupConverter.entityConvertToAppGroupListResult(list);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean createAppGroup(AppGroupCreateParam param) {
    if (StringUtils.isNotBlank(param.getName())) {
      Boolean validityName = appGroupParamCheck(CheckValidityType.NAME, param.getName(), null);
      if (!validityName) {
        throw new InfoValidityFailException(Messages.get("error.mgt.app_group.name_exists"));
      }
    }
    AppGroupEntity entity = appGroupConverter.appGroupCreateParamConvertToEntity(param);
    entity.setType(AppGroupType.CUSTOM);
    appGroupRepository.save(entity);
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getName())
            .type(TargetType.APP_GROUP)
            .build());
    return true;
  }

  @Override
  public boolean updateAppGroup(AppGroupUpdateParam param) {
    if (StringUtils.isNotBlank(param.getName())) {
      Boolean validityName =
          appGroupParamCheck(CheckValidityType.NAME, param.getName(), param.getId());
      if (!validityName) {
        throw new InfoValidityFailException(Messages.get("error.mgt.app_group.name_exists"));
      }
    }
    AppGroupEntity appGroup = appGroupRequireNonNull(param.getId());
    AppGroupEntity entity = appGroupConverter.appGroupUpdateParamConverterToEntity(param);
    BeanUtils.merge(entity, appGroup, LAST_MODIFIED_TIME, LAST_MODIFIED_BY);
    appGroupRepository.save(appGroup);
    AuditContext.setTarget(
        Target.builder()
            .id(param.getId())
            .name(param.getName())
            .type(TargetType.APP_GROUP)
            .build());
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public boolean deleteAppGroup(String id) {
    AppGroupEntity entity = appGroupRequireNonNull(id);
    appGroupRepository.deleteById(id);
    appGroupAssociationRepository.deleteAllByGroupId(id);
    AuditContext.setTarget(
        Target.builder().id(id).name(entity.getName()).type(TargetType.APP_GROUP).build());
    return true;
  }

  @Override
  public AppGroupGetResult getAppGroup(String id) {
    Optional<AppGroupEntity> optional = appGroupRepository.findById(id);
    if (optional.isPresent()) {
      AppGroupEntity entity = optional.get();
      return appGroupConverter.entityConvertToAppGroupResult(entity);
    }
    return null;
  }

  private AppGroupEntity appGroupRequireNonNull(String id) {
    Optional<AppGroupEntity> optional = appGroupRepository.findById(id);
    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.app_group.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    return optional.get();
  }

  @Override
  public Boolean batchRemoveAssociation(String id, List<String> appIds) {
    Optional<AppGroupEntity> optional = appGroupRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.app_group.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    appIds.forEach(appId -> appGroupAssociationRepository.deleteByGroupIdAndAppId(id, appId));
    List<Target> targets =
        new ArrayList<>(
            appIds.stream()
                .map(i -> Target.builder().id(i).name("").type(TargetType.APPLICATION).build())
                .toList());
    targets.add(Target.builder().id(id).name("").type(TargetType.APP_GROUP).build());
    AuditContext.setTarget(targets);
    return true;
  }

  @Override
  public Page<AppListResult> getAppGroupAssociationList(
      PageModel model, String id, AppGroupAssociationListQuery query) {

    AppGroupAssociationListQueryParam param =
        appConverter.appGroupAssociationListQueryToQueryParam(id, query);

    org.springframework.data.domain.Page<AppEntity> page =
        appGroupAssociationRepository.getAppGroupAssociationList(
            param, PageRequest.of(model.getCurrent(), model.getPageSize()));
    return appConverter.entityConvertToAppListResult(page);
  }

  private Boolean appGroupParamCheck(CheckValidityType type, String value, String id) {
    if (StringUtils.isEmpty(value)) {
      return true;
    }

    value = value.trim();
    AppGroupEntity entity = new AppGroupEntity();
    boolean result = false;

    if (Objects.nonNull(id)) {
      entity = appGroupRepository.findById(id).orElse(new AppGroupEntity());
    }

    if (CheckValidityType.NAME.equals(type)) {
      if (StringUtils.equals(entity.getName(), value)) {
        return true;
      }
      result = !appGroupRepository.exists(Example.of(new AppGroupEntity().setName(value)));
    }
    return result;
  }

  private final AppGroupRepository appGroupRepository;

  private final AppGroupConverter appGroupConverter;

  private final AppConverter appConverter;

  private final AppGroupAssociationRepository appGroupAssociationRepository;
}
