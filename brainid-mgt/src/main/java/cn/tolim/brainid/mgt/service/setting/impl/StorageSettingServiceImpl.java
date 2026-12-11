package cn.tolim.brainid.mgt.service.setting.impl;

import static cn.tolim.brainid.core.context.ContextService.addImgSrcHostContentSecurityPolicy;
import static cn.tolim.brainid.core.setting.StorageProviderSettingConstants.STORAGE_BEAN_NAME;
import static cn.tolim.brainid.core.setting.StorageProviderSettingConstants.STORAGE_PROVIDER_KEY;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.mgt.converter.setting.StorageSettingConverter;
import cn.tolim.brainid.mgt.pojo.result.setting.StorageProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.StorageConfigSaveParam;
import cn.tolim.brainid.mgt.service.setting.StorageSettingService;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class StorageSettingServiceImpl extends SettingServiceImpl implements StorageSettingService {

  private final Logger logger = LoggerFactory.getLogger(this.getClass());

  @Override
  public Boolean disableStorage() {
    removeSetting(STORAGE_PROVIDER_KEY);

    ApplicationContextHelp.refresh(STORAGE_BEAN_NAME);
    return Boolean.TRUE;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean saveStorageConfig(StorageConfigSaveParam param) {
    try {
      SettingEntity entity = storageSettingsConverter.storageConfigSaveParamToEntity(param);
      Boolean setting = saveSetting(entity);
      ApplicationContextHelp.refresh(STORAGE_BEAN_NAME);

      ObjectMapper objectMapper = EncryptionModule.defaultTypingMapper();
      StorageConfig config = objectMapper.readValue(entity.getValue(), StorageConfig.class);
      if (!Objects.isNull(Objects.requireNonNull(config).getConfig())) {
        addImgSrcHostContentSecurityPolicy(config.getConfig().getDomain());
      }
      return setting;
    } catch (JacksonException e) {
      logger.error(Messages.get("log.mgt.storage.save_failed"), e);
      throw new BrainIdException(Messages.get("error.mgt.storage.save_failed"));
    }
  }

  @Override
  public StorageProviderConfigResult getStorageConfig() {
    SettingEntity entity = getSetting(STORAGE_PROVIDER_KEY);
    return storageSettingsConverter.entityToStorageProviderConfig(entity);
  }

  private final StorageSettingConverter storageSettingsConverter;
  private final SettingRepository settingRepository;

  public StorageSettingServiceImpl(
      SettingRepository settingsRepository,
      StorageSettingConverter storageSettingsConverter,
      SettingRepository settingRepository) {
    super(settingsRepository);
    this.storageSettingsConverter = storageSettingsConverter;
    this.settingRepository = settingRepository;
  }
}
