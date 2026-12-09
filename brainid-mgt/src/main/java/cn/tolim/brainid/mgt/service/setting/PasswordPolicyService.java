package cn.tolim.brainid.mgt.service.setting;

import cn.tolim.brainid.mgt.pojo.result.setting.PasswordPolicyConfigResult;
import cn.tolim.brainid.mgt.pojo.result.setting.WeakPasswordLibListResult;
import cn.tolim.brainid.mgt.pojo.save.setting.PasswordPolicySaveParam;
import java.util.List;

public interface PasswordPolicyService extends SettingService {

  PasswordPolicyConfigResult getPasswordPolicyConfig();

  Boolean savePasswordPolicyConfig(PasswordPolicySaveParam param);

  List<WeakPasswordLibListResult> getWeakPasswordLibList();
}
