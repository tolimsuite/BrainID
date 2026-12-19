package cn.tolim.brainid.openapi.service.impl;

import static cn.tolim.brainid.support.constant.BrainIdConstants.ROOT_NODE;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.enums.app.OpenApiScope;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.openapi.authorization.OpenApiAccessContext;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.converter.OrganizationConverter;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import cn.tolim.brainid.openapi.pojo.result.OrganizationChildResult;
import cn.tolim.brainid.openapi.pojo.result.OrganizationResult;
import cn.tolim.brainid.openapi.pojo.save.OrganizationCreateParam;
import cn.tolim.brainid.openapi.pojo.update.OrganizationUpdateParam;
import cn.tolim.brainid.openapi.service.OrganizationService;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import cn.tolim.brainid.support.util.BeanUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.PageRequest;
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
    openApiAccessContext.requireScope(OpenApiScope.ORGANIZATION_WRITE);

    OrganizationEntity entity = organizationConverter.orgCreateParamConvertToEntity(param);

    OrganizationEntity parent =
        organizationRepository
            .findById(param.getParentId())
            .orElseThrow(() -> new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST));
    openApiAccessContext.requireOrganizationAllowed(parent.getId());

    organizationRepository.save(entity);

    entity.setDisplayPath(
        StringUtils.isEmpty(parent.getPath())
            ? SEPARATE + entity.getName()
            : parent.getDisplayPath() + SEPARATE + entity.getName());

    entity.setPath(
        StringUtils.isEmpty(parent.getPath())
            ? SEPARATE + entity.getId()
            : parent.getPath() + SEPARATE + entity.getId());

    if (parent.getLeaf()) {
      organizationRepository.updateIsLeaf(parent.getId(), false);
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
    openApiAccessContext.requireScope(OpenApiScope.ORGANIZATION_WRITE);
    OrganizationEntity organization = organizationConverter.orgUpdateParamConvertToEntity(param);
    Optional<OrganizationEntity> optional = this.organizationRepository.findById(param.getId());
    if (optional.isPresent()) {
      OrganizationEntity entity = optional.get();
      openApiAccessContext.requireOrganizationAllowed(entity.getId());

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
    openApiAccessContext.requireScope(OpenApiScope.ORGANIZATION_WRITE);
    organizationRepository
        .findById(id)
        .orElseThrow(() -> new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST));
    openApiAccessContext.requireOrganizationAllowed(id);
    organizationRepository.updateStatus(id, enabled);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void deleteOrg(String id) {
    openApiAccessContext.requireScope(OpenApiScope.ORGANIZATION_WRITE);
    Optional<OrganizationEntity> optional = organizationRepository.findById(id);
    if (optional.isPresent()) {
      openApiAccessContext.requireOrganizationAllowed(id);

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
    openApiAccessContext.requireScope(OpenApiScope.ORGANIZATION_READ);
    OrganizationEntity entity =
        organizationRepository
            .findById(id)
            .orElseThrow(() -> new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST));
    openApiAccessContext.requireOrganizationAllowed(id);
    return organizationConverter.entityConvertToOrgDetailResult(entity);
  }

  @Override
  public Page<OrganizationChildResult> getChildOrganization(
      String parentId, PageModel pageModel) {
    openApiAccessContext.requireScope(OpenApiScope.ORGANIZATION_READ);
    organizationRepository
        .findById(parentId)
        .orElseThrow(() -> new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST));
    openApiAccessContext.requireOrganizationAllowed(parentId);
    org.springframework.data.domain.Page<OrganizationEntity> entityPage =
        organizationRepository.findByParentIdOrderByOrderAsc(
            parentId, PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize()));
    Page<OrganizationChildResult> page = new Page<>();
    page.setList(organizationConverter.entityConvertToChildOrgListResult(entityPage.getContent()));
    page.setPagination(
        Page.Pagination.builder()
            .total(entityPage.getTotalElements())
            .totalPages(entityPage.getTotalPages())
            .current(entityPage.getNumber() + 1)
            .build());
    return page;
  }

  public Integer getOrgMemberCount(String orgId) {
    return organizationRepository.getOrgMemberList(orgId).size();
  }

  @Override
  public String getOrganizationIdByExternalId(String externalId) {
    openApiAccessContext.requireScope(OpenApiScope.ORGANIZATION_READ);
    OrganizationEntity organization =
        organizationRepository
            .findByExternalId(externalId)
            .orElseThrow(() -> new OpenApiException(OpenApiStatus.DEPARTMENT_NOT_EXIST));
    openApiAccessContext.requireOrganizationAllowed(organization.getId());
    return organization.getId();
  }

  private final OrganizationConverter organizationConverter;

  private final OrganizationRepository organizationRepository;

  private final OpenApiAccessContext openApiAccessContext;
}
