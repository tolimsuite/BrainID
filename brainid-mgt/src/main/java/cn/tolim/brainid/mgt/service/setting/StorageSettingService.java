package cn.tolim.brainid.mgt.service.setting;

import cn.tolim.brainid.mgt.pojo.result.setting.StorageProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.StorageConfigSaveParam;

public interface StorageSettingService extends SettingService {

  Boolean disableStorage();

  Boolean saveStorageConfig(StorageConfigSaveParam param);

  StorageProviderConfigResult getStorageConfig();
}
