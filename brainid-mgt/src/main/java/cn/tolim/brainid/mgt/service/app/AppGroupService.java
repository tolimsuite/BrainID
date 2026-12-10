package cn.tolim.brainid.mgt.service.app;

import cn.tolim.brainid.mgt.pojo.query.app.AppGroupAssociationListQuery;
import cn.tolim.brainid.mgt.pojo.query.app.AppGroupListQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppGroupGetResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppGroupListResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppGroupCreateParam;
import cn.tolim.brainid.mgt.pojo.update.app.AppGroupUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;

public interface AppGroupService {

  Page<AppGroupListResult> getAppGroupList(PageModel pageModel, AppGroupListQuery query);

  Boolean createAppGroup(AppGroupCreateParam param);

  boolean updateAppGroup(AppGroupUpdateParam param);

  boolean deleteAppGroup(String id);

  AppGroupGetResult getAppGroup(String id);

  Boolean batchRemoveAssociation(String id, List<String> appIds);

  Page<AppListResult> getAppGroupAssociationList(
      PageModel page, String id, AppGroupAssociationListQuery query);
}
