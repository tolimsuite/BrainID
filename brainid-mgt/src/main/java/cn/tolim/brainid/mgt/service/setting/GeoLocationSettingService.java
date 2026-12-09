package cn.tolim.brainid.mgt.service.setting;

import cn.tolim.brainid.mgt.pojo.result.setting.GeoIpProviderResult;
import cn.tolim.brainid.mgt.pojo.save.setting.GeoIpProviderSaveParam;
import cn.tolim.brainid.support.geo.GeoLocation;

public interface GeoLocationSettingService extends SettingService {

  Boolean saveGeoIpLibrary(GeoIpProviderSaveParam param);

  GeoIpProviderResult getGeoIpLibrary();

  GeoLocation getGeoLocation(String ip);
}
