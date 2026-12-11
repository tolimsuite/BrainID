package cn.tolim.brainid.mgt.initializer;

import static cn.tolim.brainid.communal.geo.ip2region.Ip2regionGeoLocationParserImpl.IP2REGION;
import static cn.tolim.brainid.core.setting.GeoIpProviderConstants.IPADDRESS_SETTING_NAME;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.geo.GeoLocationProviderConfig;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class GeoIpProviderInitializer extends AbstractSystemInitializer {

  private final Logger logger = LoggerFactory.getLogger(GeoIpProviderInitializer.class);

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void init() throws InitializationException {

    try {
      SettingEntity optional = settingRepository.findByName(IPADDRESS_SETTING_NAME);
      if (Objects.isNull(optional)) {
        logger.info(Messages.get("log.mgt.initializer.geo_ip_provider"));
        SettingEntity setting = new SettingEntity();
        setting.setName(IPADDRESS_SETTING_NAME);
        ObjectMapper objectMapper = EncryptionModule.defaultTypingMapper();
        setting.setValue(
            objectMapper.writeValueAsString(new GeoLocationProviderConfig(IP2REGION, null)));
        setting.setDesc(IP2REGION.getName());
        setting.setRemark("The system initializes the default configuration.");
        settingRepository.save(setting);
      }
    } catch (JacksonException e) {
      throw new InitializationException(e);
    }
  }

  @Override
  public int getOrder() {
    return 2;
  }

  private final SettingRepository settingRepository;

  public GeoIpProviderInitializer(SettingRepository settingRepository) {
    this.settingRepository = settingRepository;
  }
}
