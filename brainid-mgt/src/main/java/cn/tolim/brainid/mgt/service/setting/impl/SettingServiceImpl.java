package cn.tolim.brainid.mgt.service.setting.impl;

import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.service.setting.SettingService;
import cn.tolim.brainid.support.util.BeanUtils;
import java.util.List;
import java.util.Objects;
import lombok.AllArgsConstructor;

@AllArgsConstructor
public class SettingServiceImpl implements SettingService {

  @Override
  public Boolean saveSetting(SettingEntity entity) {
    SettingEntity setting = getSetting(entity.getName());
    SettingEntity saveEntity = entity;

    if (!Objects.isNull(setting)) {
      BeanUtils.merge(entity, setting, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
      saveEntity = setting;
    }
    settingsRepository.save(saveEntity);
    return Boolean.TRUE;
  }

  @Override
  public SettingEntity getSetting(String name) {
    return settingsRepository.findByName(name);
  }

  @Override
  public List<SettingEntity> findByNameLike(String name) {
    return settingsRepository.findByNameLike(name);
  }

  @Override
  public Boolean removeSetting(String name) {
    settingsRepository.deleteByName(name);
    return Boolean.TRUE;
  }

  private final SettingRepository settingsRepository;
}
