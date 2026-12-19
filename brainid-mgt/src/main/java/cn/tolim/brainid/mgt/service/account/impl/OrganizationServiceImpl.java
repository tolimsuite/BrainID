package cn.tolim.brainid.mgt.service.account.impl;

import static cn.tolim.brainid.support.constant.BrainIdConstants.ROOT_NODE;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.mgt.converter.account.OrganizationConverter;
import cn.tolim.brainid.mgt.pojo.result.account.*;
import cn.tolim.brainid.mgt.pojo.save.account.OrganizationCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.OrganizationUpdateParam;
import cn.tolim.brainid.mgt.service.account.OrganizationService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import cn.tolim.brainid.support.util.BeanUtils;
import com.google.common.collect.Lists;
import java.time.LocalDateTime;
import java.util.*;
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
  public Boolean createOrg(OrganizationCreateParam param) {

    OrganizationEntity entity = organizationConverter.orgCreateParamConvertToEntity(param);
    entity.setId(UUID.randomUUID().toString());

    Optional<OrganizationEntity> parent = organizationRepository.findById(param.getParentId());

    parent.ifPresent(parentOrg ->
        entity.setDisplayPath(
            StringUtils.isEmpty(parentOrg.getPath())
                ? SEPARATE + entity.getName()
                : parentOrg.getDisplayPath() + SEPARATE + entity.getName()));

    parent.ifPresent(parentOrg ->
        entity.setPath(
            StringUtils.isEmpty(parentOrg.getPath())
                ? SEPARATE + entity.getId()
                : parentOrg.getPath() + SEPARATE + entity.getId()));

    entity.setCreateTime(LocalDateTime.now());
    entity.setUpdateTime(LocalDateTime.now());
    entity.setCreateBy(SecurityUtils.getCurrentUserId());
    entity.setUpdateBy(SecurityUtils.getCurrentUserId());
    organizationRepository.batchSave(Lists.newArrayList(entity));

    if (parent.isPresent() && parent.get().getLeaf()) {
      organizationRepository.updateIsLeaf(parent.get().getId(), false);
    }
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getName())
            .type(TargetType.ORGANIZATION)
            .build());
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean updateOrg(OrganizationUpdateParam param) {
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
      AuditContext.setTarget(
          Target.builder()
              .id(entity.getId())
              .name(entity.getName())
              .type(TargetType.ORGANIZATION)
              .build());

      BeanUtils.merge(organization, entity, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
      organizationRepository.save(entity);
      return true;
    }
    return false;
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
  public Boolean updateStatus(String id, boolean enabled) {
    return organizationRepository.updateStatus(id, enabled) > 0;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean deleteOrg(String id) {
    Optional<OrganizationEntity> optional = organizationRepository.findById(id);
    if (optional.isPresent()) {

      List<OrganizationEntity> list = organizationRepository.findByParentId(id);
      if (CollectionUtils.isEmpty(list)) {

        List<String> userIds = organizationRepository.getOrgMemberList(id);
        if (!userIds.isEmpty()) {
          throw new BrainIdException(
              Messages.get("error.mgt.organization.delete_contains_users"));
        }

        organizationRepository.deleteById(id);
        appAccessPolicyRepository.deleteAllBySubjectId(id);
        OrganizationEntity organizationEntity = optional.get();
        AuditContext.setTarget(
            Target.builder()
                .id(id)
                .name(organizationEntity.getName())
                .type(TargetType.ORGANIZATION)
                .build());

        list = organizationRepository.findByParentId(organizationEntity.getParentId());

        if (CollectionUtils.isEmpty(list)
            && !StringUtils.equals(ROOT_NODE, organizationEntity.getParentId())) {
          organizationRepository.updateIsLeaf(organizationEntity.getParentId(), true);
        }
        return true;
      }
      throw new BrainIdException(Messages.get("error.mgt.organization.delete_has_children"));
    }
    return false;
  }

  @Override
  public OrganizationResult getOrganization(String id) {
    Optional<OrganizationEntity> entity = organizationRepository.findById(id);
    return entity.map(organizationConverter::entityConvertToGetOrganizationResult).orElse(null);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean moveOrganization(String id, String parentId) {
    if (id.equals(parentId)) {
      throw new BrainIdException(Messages.get("error.mgt.organization.move_under_itself"));
    }
    Optional<OrganizationEntity> organization = organizationRepository.findById(id);
    if (organization.isPresent()) {
      OrganizationEntity entity = organization.get();
      String oldParentId = entity.getParentId();
      Optional<OrganizationEntity> newParentOptional = organizationRepository.findById(parentId);
      if (newParentOptional.isPresent()) {
        OrganizationEntity newParent = newParentOptional.get();
        if (isSelfOrDescendant(newParent, id)) {
          throw new BrainIdException(Messages.get("error.mgt.organization.move_under_itself"));
        }
        if (newParent.getLeaf()) {
          newParent.setLeaf(false);
          organizationRepository.save(newParent);
          Target.builder()
              .type(TargetType.ORGANIZATION)
              .id(parentId)
              .name(newParent.getName())
              .build();
        }
        entity.setParentId(parentId);

        entity.setPath(newParent.getPath() + SEPARATE + entity.getId());

        entity.setDisplayPath(newParent.getDisplayPath() + SEPARATE + entity.getName());
      }
      organizationRepository.save(entity);

      List<OrganizationEntity> oldChildList = organizationRepository.findByParentId(oldParentId);
      if (CollectionUtils.isEmpty(oldChildList)) {
        Optional<OrganizationEntity> oldParentOrganization =
            organizationRepository.findById(oldParentId);
        if (oldParentOrganization.isPresent()) {
          oldParentOrganization.get().setLeaf(true);
          organizationRepository.save(oldParentOrganization.get());
        }
      }
      AuditContext.setTarget(
          Target.builder()
              .type(TargetType.ORGANIZATION)
              .id(id)
              .name(organization.get().getName())
              .build());

      recursiveUpdateChildNodePathAndDisplayPath(entity.getId());
      return true;
    }
    return false;
  }

  private boolean isSelfOrDescendant(OrganizationEntity organization, String ancestorId) {
    String currentId = organization.getId();
    Set<String> visited = new HashSet<>();
    while (StringUtils.isNotBlank(currentId) && visited.add(currentId)) {
      if (ancestorId.equals(currentId)) {
        return true;
      }
      Optional<OrganizationEntity> current = organizationRepository.findById(currentId);
      if (current.isEmpty()) {
        return false;
      }
      currentId = current.get().getParentId();
    }
    return false;
  }

  private void recursiveUpdateChildNodePathAndDisplayPath(String id) {
    Optional<OrganizationEntity> parentOrganization = organizationRepository.findById(id);
    if (parentOrganization.isPresent()) {
      OrganizationEntity parent = parentOrganization.get();
      List<OrganizationEntity> childList = organizationRepository.findByParentId(id);
      for (OrganizationEntity child : childList) {
        child.setPath(parent.getPath() + SEPARATE + child.getId());
        child.setDisplayPath(parent.getDisplayPath() + SEPARATE + child.getName());
        organizationRepository.save(child);

        if (!child.getLeaf()) {

          recursiveUpdateChildNodePathAndDisplayPath(child.getId());
        }
      }
    }
  }

  @Override
  public OrganizationRootResult getRootOrganization() {
    OrganizationEntity entity = organizationRepository.findById(ROOT_NODE).orElse(null);
    return organizationConverter.entityConvertToRootOrgListResult(entity);
  }

  @Override
  public List<OrganizationChildResult> getChildOrganization(String parentId) {
    List<OrganizationEntity> entityList =
        organizationRepository.findByParentIdOrderByOrderAsc(parentId);
    return organizationConverter.entityConvertToChildOrgListResult(entityList);
  }

  @Override
  public List<OrganizationEntity> getChildOrgList(
      String parentId, String dataOrigin, String identitySourceId) {
    return organizationRepository.findByParentIdAndDataOriginAndIdentitySourceId(
        parentId, dataOrigin, identitySourceId);
  }

  @Override
  public List<SearchOrganizationTreeResult> searchOrganizationTree(String keyWord) {
    List<OrganizationEntity> list =
        organizationRepository.findByNameLikeOrCodeLike("%" + keyWord + "%");
    if (!CollectionUtils.isEmpty(list)) {
      List<String> pathIds = Lists.newArrayList();
      for (OrganizationEntity entity : list) {
        pathIds.addAll(Lists.newArrayList(entity.getPath().split(SEPARATE)));
      }
      if (!CollectionUtils.isEmpty(pathIds)) {
        List<OrganizationEntity> entityList =
            organizationRepository.findByIdInOrderByOrderAsc(pathIds);
        return organizationConverter.entityConvertToChildOrgTreeListResult(null, entityList);
      }
    }
    return Lists.newArrayList();
  }

  @Override
  public List<SearchOrganizationResult> searchOrganization(String keyWord) {
    List<OrganizationEntity> list =
        organizationRepository.findByNameLikeOrCodeLike("%" + keyWord + "%");
    if (!CollectionUtils.isEmpty(list)) {
      return organizationConverter.entityConvertToSearchOrganizationResult(list);
    }
    return new ArrayList<>();
  }

  @Override
  public OrganizationEntity getById(String id) {
    return organizationRepository.findById(id).orElse(null);
  }

  @Override
  public OrganizationEntity getOrganizationByExternalId(String id, String identitySourceId) {
    return organizationRepository.findByExternalIdAndIdentitySourceId(id, identitySourceId);
  }

  @Override
  public List<BatchOrganizationResult> batchGetOrganization(List<String> ids) {
    List<OrganizationEntity> list = organizationRepository.findAllById(ids);
    return organizationConverter.entityConvertToBatchGetOrganizationResult(list);
  }

  private final OrganizationConverter organizationConverter;

  private final OrganizationRepository organizationRepository;

  private final AppAccessPolicyRepository appAccessPolicyRepository;
}
