package cn.tolim.brainid.mgt.converter.setting;

import static cn.tolim.brainid.communal.geo.maxmind.MaxmindGeoLocationParserImpl.MAXMIND;
import static cn.tolim.brainid.communal.geo.maxmind.MaxmindGeoLocationParserImpl.SHA256_URL;
import static cn.tolim.brainid.core.setting.GeoIpProviderConstants.IPADDRESS_SETTING_NAME;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.geo.GeoLocationProviderConfig;
import cn.tolim.brainid.communal.geo.maxmind.MaxmindProviderConfig;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.mgt.pojo.result.setting.GeoIpProviderResult;
import cn.tolim.brainid.mgt.pojo.save.setting.GeoIpProviderSaveParam;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.validation.ValidationException;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class GeoLocationSettingConverter {

  private static final Logger logger = LoggerFactory.getLogger(GeoLocationSettingConverter.class);
  private static final ObjectMapper SERIALIZE_MAPPER =
      EncryptionModule.serializerEncryptWithDefaultTyping();

  private static final ObjectMapper PARSE_MAPPER =
      EncryptionModule.deserializerDecryptWithDefaultTyping();

  private static final ObjectMapper OBJECT_MAPPER = EncryptionModule.defaultTypingMapper();
  private static final ObjectMapper CONFIG_MAPPER = EncryptionModule.plainMapper();

  public SettingEntity geoLocationProviderConfigToEntity(GeoIpProviderSaveParam param) {
    try {
      SettingEntity entity = new SettingEntity();
      entity.setName(IPADDRESS_SETTING_NAME);
      String desc = null;
      if (MAXMIND.getProvider().equals(param.getProvider())) {
        desc = MAXMIND.getName();
        MaxmindProviderConfig config =
            CONFIG_MAPPER.convertValue(param.getConfig(), MaxmindProviderConfig.class);
        ValidationHelp.ValidationResult<?> validationResult = ValidationHelp.validateEntity(config);
        entity.setValue(
            SERIALIZE_MAPPER.writeValueAsString(new GeoLocationProviderConfig(MAXMIND, config)));
        if (Objects.requireNonNull(validationResult).isHasErrors()) {
          throw new ValidationException(validationResult.getMessage());
        }
        try {
          ResponseEntity<String> checkConnect =
              ApplicationContextHelp.getBean(RestTemplate.class)
                  .getForEntity(String.format(SHA256_URL, config.getSessionKey()), String.class);
          HttpStatusCode statusCode = checkConnect.getStatusCode();
          if (statusCode.isError()) {
            logger.error(Messages.get("log.mgt.geolocation.connectivity_check_failed"));
            throw new BrainIdException(
                Messages.get("error.mgt.geolocation.invalid_license"));
          }
        } catch (Exception e) {
          logger.error(Messages.get("log.mgt.geolocation.connectivity_check_failed"), e);
          throw new BrainIdException(
              Messages.get("error.mgt.geolocation.invalid_license"));
        }
      }
      entity.setDesc(desc);
      return entity;
    } catch (JacksonException e) {
      throw new BrainIdException(
          Messages.get("error.mgt.geolocation.serialize_failed"), e);
    }
  }

  public GeoIpProviderResult entityToGeoLocationProviderConfig(SettingEntity entity) {
    if (Objects.isNull(entity) || StringUtils.isBlank(entity.getValue())) {
      return null;
    }
    try {
      GeoLocationProviderConfig setting =
          PARSE_MAPPER.readValue(entity.getValue(), GeoLocationProviderConfig.class);
      if (MAXMIND.equals(setting.getProvider())) {
        MaxmindProviderConfig config = (MaxmindProviderConfig) setting.getConfig();
        return GeoIpProviderResult.builder()
            .provider(setting.getProvider().getProvider())
            .config(config)
            .enabled(true)
            .build();
      }
      return null;
    } catch (JacksonException e) {
      throw new BrainIdException(
          Messages.get("error.mgt.geolocation.parse_failed"), e);
    }
  }
}
