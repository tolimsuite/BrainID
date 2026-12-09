package cn.tolim.brainid.mgt.service.setting.impl;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.GEO_LOCATION;
import static cn.tolim.brainid.core.setting.GeoIpProviderConstants.IPADDRESS_SETTING_NAME;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.converter.setting.GeoLocationSettingConverter;
import cn.tolim.brainid.mgt.pojo.result.setting.GeoIpProviderResult;
import cn.tolim.brainid.mgt.pojo.save.setting.GeoIpProviderSaveParam;
import cn.tolim.brainid.mgt.service.setting.GeoLocationSettingService;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class GeoLocationSettingServiceImpl extends SettingServiceImpl
    implements GeoLocationSettingService {

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean saveGeoIpLibrary(GeoIpProviderSaveParam param) {
    SettingEntity settingEntity =
        geoLocationSettingsConverter.geoLocationProviderConfigToEntity(param);
    Boolean success = saveSetting(settingEntity);
    ApplicationContextHelp.refresh(GEO_LOCATION);
    return success;
  }

  @Override
  public GeoIpProviderResult getGeoIpLibrary() {
    return geoLocationSettingsConverter.entityToGeoLocationProviderConfig(
        getSetting(IPADDRESS_SETTING_NAME));
  }

  @Override
  public GeoLocation getGeoLocation(String ip) {
    return geoLocationParser.getGeoLocation(ip);
  }

  private final GeoLocationParser geoLocationParser;
  private final GeoLocationSettingConverter geoLocationSettingsConverter;

  public GeoLocationSettingServiceImpl(
      SettingRepository settingsRepository,
      GeoLocationParser geoLocationParser,
      GeoLocationSettingConverter geoLocationSettingsConverter) {
    super(settingsRepository);
    this.geoLocationParser = geoLocationParser;
    this.geoLocationSettingsConverter = geoLocationSettingsConverter;
  }
}
