package cn.tolim.brainid.mgt.service.authn;

import cn.tolim.brainid.mgt.pojo.query.authn.AuthenticationPolicyListQuery;
import cn.tolim.brainid.mgt.pojo.result.authn.AuthenticationPolicyResult;
import cn.tolim.brainid.mgt.pojo.result.authn.RegionOptionResult;
import cn.tolim.brainid.mgt.pojo.save.authn.AuthenticationPolicySaveParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;

public interface AuthenticationPolicyService {

  Page<AuthenticationPolicyResult> getPolicyList(PageModel pageModel, AuthenticationPolicyListQuery query);

  AuthenticationPolicyResult getPolicy(String id);

  String createPolicy(AuthenticationPolicySaveParam param);

  Boolean updatePolicy(String id, AuthenticationPolicySaveParam param);

  Boolean deletePolicy(String id);

  Boolean updatePolicyStatus(String id, boolean enabled);

  List<RegionOptionResult> getRegions();
}
