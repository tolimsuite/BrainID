package cn.tolim.brainid.core.configuration;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.communal.storage.StorageFactory;
import cn.tolim.brainid.communal.storage.impl.NoneStorage;
import cn.tolim.brainid.core.setting.StorageProviderSettingConstants;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Configuration
public class StorageConfiguration {

  @Bean(name = StorageProviderSettingConstants.STORAGE_BEAN_NAME)
  @RefreshScope
  public Storage storage() {
    SettingEntity setting =
        repository.findByName(StorageProviderSettingConstants.STORAGE_PROVIDER_KEY);
    ObjectMapper objectMapper = EncryptionModule.deserializerDecryptWithDefaultTyping();
    try {
      if (!Objects.isNull(setting) && StringUtils.isNotEmpty(setting.getValue())) {
        return StorageFactory.getStorage(
            objectMapper.readValue(setting.getValue(), StorageConfig.class));
      }
    } catch (Exception e) {
      log.error(Messages.get("log.core.storage.create_failed", e.getMessage()), e);
    }
    return new NoneStorage();
  }

  private final SettingRepository repository;

  public StorageConfiguration(SettingRepository settingRepository) {
    this.repository = settingRepository;
  }
}
