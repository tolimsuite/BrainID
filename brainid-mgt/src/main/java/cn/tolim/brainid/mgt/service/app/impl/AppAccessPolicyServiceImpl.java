package cn.tolim.brainid.mgt.service.app.impl;

import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.app.AppAccessPolicyEntity;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.po.AppAccessPolicyPO;
import cn.tolim.brainid.communal.entity.app.query.AppAccessPolicyQueryParam;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.mgt.converter.app.AppAccessPolicyConverter;
import cn.tolim.brainid.mgt.pojo.query.app.AppAccessPolicyQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppAccessPolicyResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppAccessPolicyCreateParam;
import cn.tolim.brainid.mgt.service.app.AppAccessPolicyService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.util.BeanUtils;
import java.util.List;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@AllArgsConstructor
public class AppAccessPolicyServiceImpl implements AppAccessPolicyService {

  @Override
  public Page<AppAccessPolicyResult> getAppAccessPolicyList(
      PageModel pageModel, AppAccessPolicyQuery query) {

    AppAccessPolicyQueryParam param =
        appAccessPolicyConverter.appAccessPolicyQueryToQueryParam(query);

    PageRequest request = PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize());

    org.springframework.data.domain.Page<AppAccessPolicyPO> list =
        appAccessPolicyRepository.getAppPolicyList(param, request);
    return appAccessPolicyConverter.appPolicyEntityListConvertToAppPolicyResult(list);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean createAppAccessPolicy(AppAccessPolicyCreateParam param) {
    List<AppAccessPolicyEntity> list =
        appAccessPolicyConverter.appPolicyCreateParamConvertToEntity(param);

    for (AppAccessPolicyEntity policy : list) {
      Optional<AppAccessPolicyEntity> policyEntity =
          appAccessPolicyRepository.findByAppIdAndSubjectIdAndSubjectType(
              policy.getAppId(), policy.getSubjectId(), policy.getSubjectType());
      if (policyEntity.isEmpty()) {
        appAccessPolicyRepository.save(policy);
        setAuditTarget(policy);
        continue;
      }
      AppAccessPolicyEntity entity = policyEntity.get();
      BeanUtils.merge(policy, entity, LAST_MODIFIED_TIME, LAST_MODIFIED_BY);
      appAccessPolicyRepository.save(entity);
      setAuditTarget(entity);
    }
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean deleteAppAccessPolicy(String id) {
    Optional<AppAccessPolicyEntity> optional = appAccessPolicyRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.app_access_policy.delete_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    AppAccessPolicyEntity entity = optional.get();
    appAccessPolicyRepository.deleteById(id);
    setAuditTarget(entity);
    return true;
  }

  @Override
  public Boolean enableAppAccessPolicy(String id) {
    Optional<AppAccessPolicyEntity> optional = appAccessPolicyRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.app_access_policy.enable_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    Integer count = appAccessPolicyRepository.updateStatus(id, Boolean.TRUE);
    AppAccessPolicyEntity entity = optional.get();
    setAuditTarget(entity);
    return count > 0;
  }

  @Override
  public Boolean disableAppAccessPolicy(String id) {
    Optional<AppAccessPolicyEntity> optional = appAccessPolicyRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.app_access_policy.disable_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    AppAccessPolicyEntity entity = optional.get();
    Integer count = appAccessPolicyRepository.updateStatus(id, Boolean.FALSE);
    setAuditTarget(entity);
    return count > 0;
  }

  private void setAuditTarget(AppAccessPolicyEntity entity) {
    Optional<AppEntity> appEntityOptional = appRepository.findById(entity.getAppId());
    appEntityOptional.ifPresent(appEntity ->
        AuditContext.addTarget(
            Target.builder()
                .id(entity.getAppId())
                .name(appEntity.getName())
                .type(TargetType.APPLICATION)
                .build()));

    switch (entity.getSubjectType()) {
      case USER ->
          userRepository
              .findById(entity.getSubjectId())
              .ifPresent(userEntity ->
                  AuditContext.addTarget(
                      Target.builder()
                          .id(entity.getSubjectId())
                          .name(userEntity.getUsername())
                          .type(TargetType.USER)
                          .build()));
      case USER_GROUP ->
          userGroupRepository
              .findById(entity.getSubjectId())
              .ifPresent(groupEntity ->
                  AuditContext.addTarget(
                      Target.builder()
                          .id(entity.getSubjectId())
                          .name(groupEntity.getName())
                          .type(TargetType.USER_GROUP)
                          .build()));
      case ORGANIZATION ->
          organizationRepository
              .findById(entity.getSubjectId())
              .ifPresent(organizationEntity ->
                  AuditContext.addTarget(
                      Target.builder()
                          .id(entity.getSubjectId())
                          .name(organizationEntity.getName())
                          .type(TargetType.ORGANIZATION)
                          .build()));
    }
  }

  private final AppAccessPolicyConverter appAccessPolicyConverter;

  private final AppAccessPolicyRepository appAccessPolicyRepository;

  private final UserRepository userRepository;

  private final OrganizationRepository organizationRepository;

  private final UserGroupRepository userGroupRepository;

  private final AppRepository appRepository;
}
