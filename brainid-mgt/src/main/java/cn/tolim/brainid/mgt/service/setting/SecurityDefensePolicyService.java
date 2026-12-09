package cn.tolim.brainid.mgt.service.setting;

import cn.tolim.brainid.mgt.pojo.result.setting.SecurityDefensePolicyConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.SecurityDefensePolicyParam;

public interface SecurityDefensePolicyService {

  Boolean saveSecurityDefensePolicyConfig(SecurityDefensePolicyParam param);

  SecurityDefensePolicyConfigResult getSecurityPolicyConfig();
}
