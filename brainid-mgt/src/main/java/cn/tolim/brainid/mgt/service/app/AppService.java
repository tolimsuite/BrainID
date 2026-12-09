package cn.tolim.brainid.mgt.service.app;

import cn.tolim.brainid.mgt.pojo.result.app.AppCreateResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppGetResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppCreateParam;
import cn.tolim.brainid.mgt.pojo.update.app.AppSaveConfigParam;
import cn.tolim.brainid.mgt.pojo.update.app.AppUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;

public interface AppService {

  Page<AppListResult> getAppList(
      PageModel pageModel, cn.tolim.brainid.mgt.pojo.query.app.AppQuery query);

  AppCreateResult createApp(AppCreateParam param);

  boolean updateApp(AppUpdateParam param);

  boolean deleteApp(String id);

  AppGetResult getApp(String id);

  Boolean enableApp(String id);

  Boolean disableApp(String id);

  Boolean saveAppConfig(AppSaveConfigParam param);

  Object getAppConfig(String appId);
}
