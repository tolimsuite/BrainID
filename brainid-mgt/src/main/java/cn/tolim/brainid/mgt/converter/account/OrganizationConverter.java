package cn.tolim.brainid.mgt.converter.account;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.mgt.pojo.result.account.BatchOrganizationResult;
import cn.tolim.brainid.mgt.pojo.result.account.OrganizationChildResult;
import cn.tolim.brainid.mgt.pojo.result.account.OrganizationResult;
import cn.tolim.brainid.mgt.pojo.result.account.OrganizationRootResult;
import cn.tolim.brainid.mgt.pojo.result.account.SearchOrganizationResult;
import cn.tolim.brainid.mgt.pojo.result.account.SearchOrganizationTreeResult;
import cn.tolim.brainid.mgt.pojo.save.account.OrganizationCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.OrganizationUpdateParam;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.security.userdetails.DataOrigin;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.JdkIdGenerator;

@Component
public class OrganizationConverter {

  public List<OrganizationChildResult> entityConvertToChildOrgListResult(
      List<OrganizationEntity> data) {
    List<OrganizationChildResult> list = new ArrayList<>();
    if (!CollectionUtils.isEmpty(data)) {
      for (OrganizationEntity entity : data) {
        list.add(entityConvertToChildOrgListResult(entity));
      }
    }
    return list;
  }

  public List<SearchOrganizationTreeResult> entityConvertToChildOrgTreeListResult(
      String parentId, List<OrganizationEntity> data) {
    List<SearchOrganizationTreeResult> list = new ArrayList<>();
    List<OrganizationEntity> entityList =
        data.stream().filter(one -> Objects.equals(parentId, one.getParentId())).toList();
    for (OrganizationEntity organizationEntity : entityList) {
      SearchOrganizationTreeResult result =
          entityConvertToChildOrgTreeListResult(organizationEntity);
      result.setChildren(entityConvertToChildOrgTreeListResult(organizationEntity.getId(), data));
      list.add(result);
    }
    return list;
  }

  public OrganizationChildResult entityConvertToChildOrgListResult(OrganizationEntity data) {
    if (data == null) {
      return null;
    }
    OrganizationChildResult result = new OrganizationChildResult();
    result.setId(data.getId());
    result.setName(data.getName());
    result.setParentId(data.getParentId());
    result.setDisplayPath(data.getDisplayPath());
    result.setCode(data.getCode());
    result.setExternalId(data.getExternalId());
    result.setType(data.getType() == null ? null : data.getType().getDesc());
    result.setDataOrigin(data.getDataOrigin());
    result.setOrder(data.getOrder() == null ? null : data.getOrder().intValue());
    result.setEnabled(data.getEnabled());
    result.setLeaf(data.getLeaf());
    return result;
  }

  public SearchOrganizationTreeResult entityConvertToChildOrgTreeListResult(
      OrganizationEntity data) {
    if (data == null) {
      return null;
    }
    SearchOrganizationTreeResult result = new SearchOrganizationTreeResult();
    result.setId(data.getId());
    result.setName(data.getName());
    result.setParentId(data.getParentId());
    result.setDisplayPath(data.getDisplayPath());
    result.setCode(data.getCode());
    result.setExternalId(data.getExternalId());
    result.setType(data.getType() == null ? null : data.getType().getDesc());
    result.setDataOrigin(data.getDataOrigin());
    result.setOrder(data.getOrder() == null ? null : data.getOrder().intValue());
    result.setEnabled(data.getEnabled());
    result.setLeaf(data.getLeaf());
    return result;
  }

  public OrganizationRootResult entityConvertToRootOrgListResult(OrganizationEntity data) {
    if (data == null) {
      return null;
    }
    OrganizationRootResult result = new OrganizationRootResult();
    result.setId(data.getId());
    result.setName(data.getName());
    result.setParentId(data.getParentId());
    result.setDisplayPath(data.getDisplayPath());
    result.setCode(data.getCode());
    result.setExternalId(data.getExternalId());
    result.setType(data.getType() == null ? null : data.getType().getDesc());
    result.setDataOrigin(data.getDataOrigin());
    result.setOrder(data.getOrder() == null ? null : String.valueOf(data.getOrder()));
    result.setEnabled(data.getEnabled());
    result.setLeaf(data.getLeaf());
    return result;
  }

  public OrganizationEntity orgCreateParamConvertToEntity(OrganizationCreateParam param) {
    OrganizationEntity entity = new OrganizationEntity();
    entity.setName(param.getName());
    entity.setCode(param.getCode());
    entity.setType(param.getType());
    entity.setParentId(
        param.getParentId() == null ? BrainIdConstants.ROOT_NODE : param.getParentId());
    entity.setExternalId(
        param.getExternalId() == null
            ? new JdkIdGenerator().generateId().toString()
            : param.getExternalId());
    entity.setOrder(param.getOrder() == null ? 9999L : Long.valueOf(param.getOrder()));
    entity.setDataOrigin(DataOrigin.INPUT.getType());
    entity.setLeaf(Boolean.TRUE);
    entity.setEnabled(Boolean.TRUE);
    return entity;
  }

  public OrganizationEntity orgUpdateParamConvertToEntity(OrganizationUpdateParam param) {
    OrganizationEntity entity = new OrganizationEntity();
    entity.setId(param.getId());
    entity.setName(param.getName());
    entity.setType(param.getType());
    entity.setOrder(param.getOrder() == null ? null : Long.valueOf(param.getOrder()));
    entity.setEnabled(param.getEnabled());
    return entity;
  }

  public OrganizationResult entityConvertToGetOrganizationResult(OrganizationEntity organization) {
    if (organization == null) {
      return null;
    }
    OrganizationResult result = new OrganizationResult();
    result.setId(organization.getId());
    result.setName(organization.getName());
    result.setDisplayPath(organization.getDisplayPath());
    result.setCode(organization.getCode());
    result.setOrder(
        organization.getOrder() == null ? null : String.valueOf(organization.getOrder()));
    result.setType(organization.getType());
    result.setRemark(organization.getRemark());
    return result;
  }

  public BatchOrganizationResult entityConvertToBatchGetOrganizationResult(
      OrganizationEntity organization) {
    if (organization == null) {
      return null;
    }
    BatchOrganizationResult result = new BatchOrganizationResult();
    result.setId(organization.getId());
    result.setName(organization.getName());
    result.setDisplayPath(organization.getDisplayPath());
    result.setCode(organization.getCode());
    result.setOrder(
        organization.getOrder() == null ? null : String.valueOf(organization.getOrder()));
    result.setType(organization.getType());
    result.setRemark(organization.getRemark());
    return result;
  }

  public List<BatchOrganizationResult> entityConvertToBatchGetOrganizationResult(
      List<OrganizationEntity> list) {
    return list.stream().map(this::entityConvertToBatchGetOrganizationResult).toList();
  }

  public List<SearchOrganizationResult> entityConvertToSearchOrganizationResult(
      List<OrganizationEntity> list) {
    List<SearchOrganizationResult> results = new ArrayList<>();
    for (OrganizationEntity entity : list) {
      SearchOrganizationResult result = new SearchOrganizationResult();
      result.setId(entity.getId());
      result.setName(entity.getName());
      result.setParentId(entity.getParentId());
      result.setDisplayPath(entity.getDisplayPath());
      result.setCode(entity.getCode());
      result.setExternalId(entity.getExternalId());
      result.setType(entity.getType() == null ? null : entity.getType().getDesc());
      result.setDataOrigin(entity.getDataOrigin());
      result.setOrder(entity.getOrder() == null ? null : entity.getOrder().intValue());
      result.setEnabled(entity.getEnabled());
      result.setLeaf(entity.getLeaf());
      results.add(result);
    }
    return results;
  }
}
