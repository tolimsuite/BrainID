package cn.tolim.brainid.mgt.service.setting;

import cn.tolim.brainid.mgt.pojo.result.setting.SecurityBasicConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.SecurityBasicSaveParam;

public interface SecuritySettingService extends SettingService {

  SecurityBasicConfigResult getBasicConfig();

  Boolean saveBasicConfig(SecurityBasicSaveParam param);
}
