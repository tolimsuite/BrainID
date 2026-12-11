package cn.tolim.brainid.core.configuration;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.GEO_LOCATION;
import static cn.tolim.brainid.communal.geo.ip2region.Ip2regionGeoLocationParserImpl.IP2REGION;
import static cn.tolim.brainid.communal.geo.maxmind.MaxmindGeoLocationParserImpl.MAXMIND;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.geo.GeoLocationProviderConfig;
import cn.tolim.brainid.communal.geo.NoneGeoLocationParserImpl;
import cn.tolim.brainid.communal.geo.ip2region.Ip2regionGeoLocationParserImpl;
import cn.tolim.brainid.communal.geo.maxmind.MaxmindGeoLocationParserImpl;
import cn.tolim.brainid.communal.geo.maxmind.MaxmindProviderConfig;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.setting.GeoIpProviderConstants;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.i18n.Messages;
import java.io.IOException;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class GeoLocationConfiguration {
  private final Logger logger = LoggerFactory.getLogger(GeoLocationConfiguration.class);

  @RefreshScope
  @Bean(value = GEO_LOCATION)
  public GeoLocationParser geoLocation(
      SettingRepository settingRepository, RestClient.Builder restClientBuilder) {
    try {
      ObjectMapper objectMapper = EncryptionModule.deserializerDecryptWithDefaultTyping();

      SettingEntity setting =
          settingRepository.findByName(GeoIpProviderConstants.IPADDRESS_SETTING_NAME);
      if (!Objects.isNull(setting) && StringUtils.isNotBlank(setting.getValue())) {
        GeoLocationProviderConfig provider =
            objectMapper.readValue(setting.getValue(), GeoLocationProviderConfig.class);

        if (MAXMIND.equals(provider.getProvider())) {
          return new MaxmindGeoLocationParserImpl(
              (MaxmindProviderConfig) provider.getConfig(), restClientBuilder);
        }

        if (IP2REGION.equals(provider.getProvider())) {
          return new Ip2regionGeoLocationParserImpl();
        }
      }

      return new Ip2regionGeoLocationParserImpl();
    } catch (IOException e) {
      logger.error(Messages.get("log.core.geo.create_failed", e.getMessage()), e);
    }
    return new NoneGeoLocationParserImpl();
  }
}
