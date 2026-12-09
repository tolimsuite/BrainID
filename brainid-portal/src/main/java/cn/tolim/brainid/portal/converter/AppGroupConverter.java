package cn.tolim.brainid.portal.converter;

import cn.tolim.brainid.communal.entity.app.po.AppGroupPO;
import cn.tolim.brainid.communal.entity.app.query.AppGroupQueryParam;
import cn.tolim.brainid.portal.pojo.query.GetAppGroupListQuery;
import cn.tolim.brainid.portal.pojo.result.AppGroupListResult;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AppGroupConverter {

  public List<AppGroupListResult> toAppGroupList(List<AppGroupPO> appGroupPoList) {
    List<AppGroupListResult> results = new ArrayList<>();
    for (AppGroupPO po : appGroupPoList) {
      results.add(toAppGroup(po));
    }
    return results;
  }

  public AppGroupListResult toAppGroup(AppGroupPO appGroupPo) {
    AppGroupListResult result = new AppGroupListResult();
    result.setId(appGroupPo.getId());
    result.setName(appGroupPo.getName());
    result.setAppCount(Integer.valueOf(appGroupPo.getAppCount()));
    return result;
  }

  public AppGroupQueryParam toQueryParam(GetAppGroupListQuery query) {
    AppGroupQueryParam param = new AppGroupQueryParam();
    param.setName(query.getName());
    param.setAppName(query.getAppName());
    param.setCode(query.getCode());
    param.setType(query.getType());
    return param;
  }
}
