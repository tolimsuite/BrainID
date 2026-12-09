package cn.tolim.brainid.portal.service;

import cn.tolim.brainid.portal.pojo.query.GetAppGroupListQuery;
import cn.tolim.brainid.portal.pojo.result.AppGroupListResult;
import cn.tolim.brainid.portal.pojo.result.GetAppListResult;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;

public interface AppService {

  Page<GetAppListResult> getAppList(
      cn.tolim.brainid.portal.pojo.query.GetAppListQuery query, PageModel pageModel);

  List<AppGroupListResult> getAppGroupList(GetAppGroupListQuery appGroupQuery);

  Long getAppCount(String groupId);

  Long getAppCount();
}
