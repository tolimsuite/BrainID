package cn.tolim.brainid.mgt.service.app;

import cn.tolim.brainid.mgt.pojo.query.app.AppAccessPolicyQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppAccessPolicyResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppAccessPolicyCreateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;

public interface AppAccessPolicyService {

  Page<AppAccessPolicyResult> getAppAccessPolicyList(
      PageModel pageModel, AppAccessPolicyQuery query);

  Boolean createAppAccessPolicy(AppAccessPolicyCreateParam param);

  Boolean deleteAppAccessPolicy(String id);

  Boolean enableAppAccessPolicy(String id);

  Boolean disableAppAccessPolicy(String id);
}
