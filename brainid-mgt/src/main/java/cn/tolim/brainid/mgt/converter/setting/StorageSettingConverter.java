package cn.tolim.brainid.mgt.converter.setting;

import static cn.tolim.brainid.core.setting.StorageProviderSettingConstants.STORAGE_PROVIDER_KEY;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.communal.storage.StorageProviderException;
import cn.tolim.brainid.communal.storage.enums.StorageProvider;
import cn.tolim.brainid.communal.storage.impl.AliYunOssStorage;
import cn.tolim.brainid.communal.storage.impl.MinIoStorage;
import cn.tolim.brainid.communal.storage.impl.QiNiuKodoStorage;
import cn.tolim.brainid.communal.storage.impl.S3Storage;
import cn.tolim.brainid.communal.storage.impl.TencentCosStorage;
import cn.tolim.brainid.mgt.pojo.result.setting.StorageProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.StorageConfigSaveParam;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.validation.ValidationException;
import java.util.Objects;
import java.util.function.Consumer;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class StorageSettingConverter {

  private static final ObjectMapper SERIALIZE_MAPPER =
      EncryptionModule.serializerEncryptWithDefaultTyping();

  private static final ObjectMapper PARSE_MAPPER =
      EncryptionModule.deserializerDecryptWithDefaultTyping();

  private static final ObjectMapper OBJECT_MAPPER = EncryptionModule.defaultTypingMapper();
  private static final ObjectMapper CONFIG_MAPPER = EncryptionModule.plainMapper();

  public SettingEntity storageConfigSaveParamToEntity(StorageConfigSaveParam param) {
    SettingEntity entity = new SettingEntity();
    StorageProvider provider = param.getProvider();
    StorageConfig.StorageConfigBuilder builder = StorageConfig.builder();
    builder.provider(provider);
    try {
      if (provider.equals(StorageProvider.ALIYUN_OSS)) {
        AliYunOssStorage.Config config =
            CONFIG_MAPPER.convertValue(param.getConfig(), AliYunOssStorage.Config.class);
        config.setDomain(getUrl(config.getDomain()));
        config.setEndpoint(getUrl(config.getEndpoint()));
        builder.config(config);
        validateEntity(ValidationHelp.validateEntity(config));
        AliYunOssStorage.Config unencryptedConfig = new AliYunOssStorage.Config();
        BeanUtils.copyProperties(config, unencryptedConfig);
        unencryptedConfig.setAccessKeySecret(
            Objects.toString(param.getConfig().get("accessKeySecret"), null));
        checkStorage(AliYunOssStorage::new, unencryptedConfig);
      } else if (provider.equals(StorageProvider.TENCENT_COS)) {
        TencentCosStorage.Config config =
            CONFIG_MAPPER.convertValue(param.getConfig(), TencentCosStorage.Config.class);
        config.setDomain(getUrl(config.getDomain()));
        builder.config(config);
        validateEntity(ValidationHelp.validateEntity(config));
        TencentCosStorage.Config unencryptedConfig = new TencentCosStorage.Config();
        BeanUtils.copyProperties(config, unencryptedConfig);
        unencryptedConfig.setSecretKey(Objects.toString(param.getConfig().get("secretKey"), null));
        checkStorage(TencentCosStorage::new, unencryptedConfig);
      } else if (provider.equals(StorageProvider.QINIU_KODO)) {
        QiNiuKodoStorage.Config config =
            CONFIG_MAPPER.convertValue(param.getConfig(), QiNiuKodoStorage.Config.class);
        config.setDomain(getUrl(config.getDomain()));
        builder.config(config);
        validateEntity(ValidationHelp.validateEntity(config));
        QiNiuKodoStorage.Config unencryptedConfig = new QiNiuKodoStorage.Config();
        BeanUtils.copyProperties(config, unencryptedConfig);
        unencryptedConfig.setSecretKey(Objects.toString(param.getConfig().get("secretKey"), null));
        checkStorage(QiNiuKodoStorage::new, unencryptedConfig);
      } else if (provider.equals(StorageProvider.MINIO)) {
        MinIoStorage.Config config =
            CONFIG_MAPPER.convertValue(param.getConfig(), MinIoStorage.Config.class);
        config.setEndpoint(getUrl(config.getEndpoint()));
        config.setDomain(getUrl(config.getDomain()));
        builder.config(config);
        validateEntity(ValidationHelp.validateEntity(config));
        MinIoStorage.Config unencryptedConfig = new MinIoStorage.Config();
        BeanUtils.copyProperties(config, unencryptedConfig);
        unencryptedConfig.setSecretKey(Objects.toString(param.getConfig().get("secretKey"), null));
        checkStorage(MinIoStorage::new, unencryptedConfig);
      } else if (provider.equals(StorageProvider.S3)) {
        S3Storage.Config config =
            CONFIG_MAPPER.convertValue(param.getConfig(), S3Storage.Config.class);
        config.setEndpoint(getUrl(config.getEndpoint()));
        config.setDomain(getUrl(config.getDomain()));
        builder.config(config);
        validateEntity(ValidationHelp.validateEntity(config));
        S3Storage.Config unencryptedConfig = new S3Storage.Config();
        BeanUtils.copyProperties(config, unencryptedConfig);
        unencryptedConfig.setSecretAccessKey(
            Objects.toString(param.getConfig().get("secretAccessKey"), null));
        checkStorage(S3Storage::new, unencryptedConfig);
      }
      entity.setName(STORAGE_PROVIDER_KEY);
      entity.setValue(SERIALIZE_MAPPER.writeValueAsString(builder.build()));
      entity.setDesc(provider.getDesc());
      return entity;
    } catch (JacksonException e) {
      throw new StorageProviderException(Messages.get("error.mgt.storage.invalid_config"));
    }
  }

  private static void checkStorage(Consumer<StorageConfig> consumer, StorageConfig.Config config) {
    try {
      consumer.accept(StorageConfig.builder().config(config).build());
    } catch (Exception e) {
      throw new StorageProviderException(Messages.get("error.mgt.storage.invalid_config"));
    }
  }

  private static void validateEntity(ValidationHelp.ValidationResult<?> validationResult) {
    if (Objects.requireNonNull(validationResult).isHasErrors()) {
      throw new ValidationException(validationResult.getMessage());
    }
  }

  @NonNull
  private static String getUrl(@NonNull String url) {
    return url.replaceAll("/+$", "");
  }

  public StorageProviderConfigResult entityToStorageProviderConfig(SettingEntity entity) {
    if (Objects.isNull(entity)) {
      return StorageProviderConfigResult.builder().enabled(false).build();
    }
    try {
      StorageConfig storageConfig = PARSE_MAPPER.readValue(entity.getValue(), StorageConfig.class);
      return StorageProviderConfigResult.builder()
          .provider(storageConfig.getProvider())
          .enabled(true)
          .config(storageConfig.getConfig())
          .build();
    } catch (JacksonException e) {
      throw new StorageProviderException(Messages.get("error.mgt.storage.parse_failed"));
    }
  }
}
