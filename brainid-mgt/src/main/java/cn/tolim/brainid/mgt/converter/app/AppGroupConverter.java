package cn.tolim.brainid.mgt.converter.app;

import cn.tolim.brainid.communal.entity.app.AppGroupEntity;
import cn.tolim.brainid.communal.entity.app.po.AppGroupPO;
import cn.tolim.brainid.communal.entity.app.query.AppGroupQueryParam;
import cn.tolim.brainid.mgt.pojo.query.app.AppGroupListQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppGroupGetResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppGroupListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppGroupCreateParam;
import cn.tolim.brainid.mgt.pojo.update.app.AppGroupUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AppGroupConverter {

  public Page<AppGroupListResult> entityConvertToAppGroupListResult(
      org.springframework.data.domain.Page<AppGroupPO> appGroupPoPage) {
    Page<AppGroupListResult> page = new Page<>();
    List<AppGroupListResult> list = new ArrayList<>();
    for (AppGroupPO po : appGroupPoPage.getContent()) {
      list.add(entityConvertToAppGroupListResult(po));
    }
    page.setList(list);
    page.setPagination(
        Page.Pagination.builder()
            .total(appGroupPoPage.getTotalElements())
            .totalPages(appGroupPoPage.getTotalPages())
            .current(appGroupPoPage.getPageable().getPageNumber() + 1)
            .build());
    return page;
  }

  public AppGroupListResult entityConvertToAppGroupListResult(AppGroupPO appGroupPo) {
    if (appGroupPo == null) {
      return null;
    }
    AppGroupListResult result = new AppGroupListResult();
    result.setId(appGroupPo.getId());
    result.setName(appGroupPo.getName());
    result.setCode(appGroupPo.getCode());
    result.setAppCount(
        appGroupPo.getAppCount() == null ? null : Integer.valueOf(appGroupPo.getAppCount()));
    result.setType(appGroupPo.getType());
    result.setCreateTime(appGroupPo.getCreateTime());
    result.setRemark(appGroupPo.getRemark());
    return result;
  }

  public AppGroupGetResult entityConvertToAppGroupResult(AppGroupEntity entity) {
    if (entity == null) {
      return null;
    }
    AppGroupGetResult result = new AppGroupGetResult();
    result.setId(entity.getId());
    result.setName(entity.getName());
    result.setCode(entity.getCode());
    result.setCreateTime(entity.getCreateTime());
    result.setRemark(entity.getRemark());
    return result;
  }

  public AppGroupEntity appGroupUpdateParamConverterToEntity(AppGroupUpdateParam param) {
    AppGroupEntity entity = new AppGroupEntity();
    entity.setId(param.getId());
    entity.setName(param.getName());
    entity.setCode(param.getCode());
    entity.setRemark(param.getRemark());
    return entity;
  }

  public AppGroupEntity appGroupCreateParamConvertToEntity(AppGroupCreateParam param) {
    AppGroupEntity entity = new AppGroupEntity();
    entity.setName(param.getName());
    entity.setCode(param.getCode());
    entity.setRemark(param.getRemark());
    return entity;
  }

  public AppGroupQueryParam appGroupQueryToQueryParam(AppGroupListQuery query) {
    AppGroupQueryParam param = new AppGroupQueryParam();
    param.setName(query.getName());
    param.setAppName(query.getAppName());
    param.setCode(query.getCode());
    param.setType(query.getType());
    return param;
  }
}
