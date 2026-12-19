package cn.tolim.brainid.openapi.converter;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.openapi.pojo.result.OrganizationChildResult;
import cn.tolim.brainid.openapi.pojo.result.OrganizationResult;
import cn.tolim.brainid.openapi.pojo.save.OrganizationCreateParam;
import cn.tolim.brainid.openapi.pojo.update.OrganizationUpdateParam;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.security.userdetails.DataOrigin;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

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

  public OrganizationEntity orgCreateParamConvertToEntity(OrganizationCreateParam param) {
    if (param == null) {
      return null;
    }
    OrganizationEntity entity = new OrganizationEntity();
    entity.setName(param.getName());
    entity.setCode(param.getCode());
    entity.setType(param.getType());
    entity.setParentId(
        StringUtils.hasText(param.getParentId())
            ? param.getParentId()
            : BrainIdConstants.ROOT_NODE);
    entity.setExternalId(
        StringUtils.hasText(param.getExternalId())
            ? param.getExternalId()
            : UUID.randomUUID().toString());
    entity.setDataOrigin(DataOrigin.INPUT.getType());
    entity.setLeaf(Boolean.TRUE);
    entity.setEnabled(param.getEnabled() == null ? Boolean.TRUE : param.getEnabled());
    entity.setOrder(parseOrder(param.getOrder()));
    entity.setRemark(param.getDesc());
    return entity;
  }

  public OrganizationEntity orgUpdateParamConvertToEntity(OrganizationUpdateParam param) {
    if (param == null) {
      return null;
    }
    OrganizationEntity entity = new OrganizationEntity();
    entity.setId(param.getId());
    entity.setName(param.getName());
    entity.setType(param.getType());
    entity.setOrder(parseOrder(param.getOrder()));
    entity.setEnabled(param.getEnabled());
    entity.setRemark(param.getDesc());
    return entity;
  }

  public OrganizationResult entityConvertToOrgDetailResult(OrganizationEntity organization) {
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

  private Long parseOrder(String order) {
    if (!StringUtils.hasText(order)) {
      return 9999L;
    }
    try {
      return Long.valueOf(order);
    } catch (NumberFormatException exception) {
      return 9999L;
    }
  }
}
