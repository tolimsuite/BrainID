package cn.tolim.brainid.mgt.service.setting;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import java.util.List;

public interface SettingService {

  Boolean saveSetting(SettingEntity entity);

  SettingEntity getSetting(String name);

  List<SettingEntity> findByNameLike(String name);

  Boolean removeSetting(String name);
}
