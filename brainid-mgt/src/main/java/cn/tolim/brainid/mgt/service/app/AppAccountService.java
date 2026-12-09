package cn.tolim.brainid.mgt.service.app;

import cn.tolim.brainid.mgt.pojo.query.app.AppAccountQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppAccountListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppAccountCreateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;

public interface AppAccountService {

  Page<AppAccountListResult> getAppAccountList(PageModel pageModel, AppAccountQuery query);

  Boolean createAppAccount(AppAccountCreateParam param);

  Boolean deleteAppAccount(String id);

  Boolean updateAppAccountDefault(String id, Boolean defaulted);
}
