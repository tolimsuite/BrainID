package cn.tolim.brainid.openapi.service.impl;

import static cn.tolim.brainid.support.constant.BrainIdConstants.ROOT_NODE;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.converter.OrganizationConverter;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import cn.tolim.brainid.openapi.pojo.result.OrganizationChildResult;
import cn.tolim.brainid.openapi.pojo.result.OrganizationResult;
import cn.tolim.brainid.openapi.pojo.save.OrganizationCreateParam;
import cn.tolim.brainid.openapi.pojo.update.OrganizationUpdateParam;
import cn.tolim.brainid.openapi.service.OrganizationService;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import cn.tolim.brainid.support.util.BeanUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrganizationServiceImpl implements OrganizationService {
  public static final String SEPARATE = "/";

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void createOrg(OrganizationCreateParam param) {

    OrganizationEntity entity = organizationConverter.orgCreateParamConvertToEntity(param);

    Optional<OrganizationEntity> parent = organizationRepository.findById(param.getParentId());

    organizationRepository.save(entity);

    parent.ifPresent(org ->
        entity.setDisplayPath(
            StringUtils.isEmpty(org.getPath())
                ? SEPARATE + entity.getName()
                : org.getDisplayPath() + SEPARATE + entity.getName()));

    parent.ifPresent(org ->
        entity.setPath(
            StringUtils.isEmpty(org.getPath())
                ? SEPARATE + entity.getId()
                : org.getPath() + SEPARATE + entity.getId()));

    if (parent.isPresent() && parent.get().getLeaf()) {
      organizationRepository.updateIsLeaf(parent.get().getId(), false);
    }
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getName())
            .type(TargetType.ORGANIZATION)
            .build());
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void updateOrg(OrganizationUpdateParam param) {
    OrganizationEntity organization = organizationConverter.orgUpdateParamConvertToEntity(param);
    Optional<OrganizationEntity> optional = this.organizationRepository.findById(param.getId());
    if (optional.isPresent()) {
      OrganizationEntity entity = optional.get();

      if (!optional.get().getName().equals(param.getName())) {

        organization.setDisplayPath(
            getNewDisplayPath(
                param.getId(), param.getName(), entity.getPath(), entity.getDisplayPath()));

        if (!entity.getLeaf()) {
          recursiveUpdateDisplayPath(entity.getId(), entity.getId(), param.getName());
        }
      }

      BeanUtils.merge(organization, entity, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
      organizationRepository.save(entity);
      AuditContext.setTarget(
          Target.builder()
              .id(entity.getId())
              .name(entity.getName())
              .type(TargetType.ORGANIZATION)
              .build());
      return;
    }
    throw new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST);
  }

  protected void recursiveUpdateDisplayPath(String parentId, String id, String name) {
    List<OrganizationEntity> childNodes = organizationRepository.findByParentId(parentId);
    for (OrganizationEntity org : childNodes) {
      org.setDisplayPath(getNewDisplayPath(id, name, org.getPath(), org.getDisplayPath()));
      organizationRepository.save(org);

      if (!org.getLeaf()) {

        recursiveUpdateDisplayPath(org.getId(), id, name);
      }
    }
  }

  private String getNewDisplayPath(String id, String name, String path, String displayPath) {

    String[] pathIds = path.split(SEPARATE);
    String[] pathNames = displayPath.split(SEPARATE);

    Map<String, String> pathData = new LinkedHashMap<>();
    if (pathIds.length == pathNames.length) {

      for (int i = 1; i < pathNames.length; i++) {
        pathData.put(pathIds[i], pathNames[i]);
      }
    }
    pathData.put(id, name);

    StringBuilder newDisplayPath = new StringBuilder();

    for (Map.Entry<String, String> next : pathData.entrySet()) {
      newDisplayPath.append(SEPARATE).append(next.getValue());
    }
    return newDisplayPath.toString();
  }

  @Override
  public void updateStatus(String id, boolean enabled) {
    organizationRepository
        .findById(id)
        .orElseThrow(() -> new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST));
    organizationRepository.updateStatus(id, enabled);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void deleteOrg(String id) {
    Optional<OrganizationEntity> optional = organizationRepository.findById(id);
    if (optional.isPresent()) {

      List<OrganizationEntity> list = organizationRepository.findByParentId(id);
      if (CollectionUtils.isEmpty(list)) {

        Integer count = getOrgMemberCount(id);
        if (count > 0) {
          throw new OpenApiException(OpenApiStatus.DEPARTMENT_HAS_USER);
        }

        organizationRepository.deleteById(id);
        AuditContext.setTarget(
            Target.builder()
                .id(id)
                .name(optional.get().getName())
                .type(TargetType.ORGANIZATION)
                .build());

        list = organizationRepository.findByParentId(optional.get().getParentId());

        if (CollectionUtils.isEmpty(list)
            && !StringUtils.equals(ROOT_NODE, optional.get().getParentId())) {
          organizationRepository.updateIsLeaf(optional.get().getParentId(), true);
        }
        return;
      }
      throw new OpenApiException(OpenApiStatus.DEPARTMENT_HAS_SUB_DEPARTMENT);
    }
    throw new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST);
  }

  @Override
  public OrganizationResult getOrganizationById(String id) {
    OrganizationEntity entity =
        organizationRepository
            .findById(id)
            .orElseThrow(() -> new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST));
    return organizationConverter.entityConvertToOrgDetailResult(entity);
  }

  @Override
  public List<OrganizationChildResult> getChildOrganization(String parentId) {
    organizationRepository
        .findById(parentId)
        .orElseThrow(() -> new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST));
    List<OrganizationEntity> entityList =
        organizationRepository.findByParentIdOrderByOrderAsc(parentId);
    return organizationConverter.entityConvertToChildOrgListResult(entityList);
  }

  public Integer getOrgMemberCount(String orgId) {
    return organizationRepository.getOrgMemberList(orgId).size();
  }

  @Override
  public String getOrganizationIdByExternalId(String externalId) {
    Optional<OrganizationEntity> organization = organizationRepository.findByExternalId(externalId);
    return organization
        .map(BaseEntity::getId)
        .orElseThrow(() -> new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST));
  }

  private final OrganizationConverter organizationConverter;

  private final OrganizationRepository organizationRepository;
}
