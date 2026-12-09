package cn.tolim.brainid.openapi.service;

import cn.tolim.brainid.openapi.pojo.query.OapiV1AppAccountQuery;
import cn.tolim.brainid.openapi.pojo.result.AppAccountListResult;
import cn.tolim.brainid.openapi.pojo.save.AppAccountCreateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;

public interface AppAccountService {

  Page<AppAccountListResult> getAppAccountList(PageModel pageModel, OapiV1AppAccountQuery query);

  Boolean createAppAccount(AppAccountCreateParam param);

  Boolean deleteAppAccount(String id);
}
