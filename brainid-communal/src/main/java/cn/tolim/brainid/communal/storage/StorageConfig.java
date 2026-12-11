package cn.tolim.brainid.communal.storage;

import static cn.tolim.brainid.communal.storage.impl.AliYunOssStorage.URL_REGEXP;

import cn.tolim.brainid.communal.storage.enums.StorageProvider;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.validation.constraints.NotEmpty;
import lombok.Builder;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
@Builder
public class StorageConfig {

  public StorageConfig() {}

  public StorageConfig(StorageProvider provider) {
    this.provider = provider;
  }

  public StorageConfig(StorageProvider provider, Config config) {
    this.provider = provider;
    this.config = config;
  }

  @NotEmpty(message = "{validation.communal.storage.platform.required}")
  private StorageProvider provider;

  private Config config;

  @Data
  public static class Config {

    @URL(message = "{validation.communal.storage.access_domain.invalid}", regexp = URL_REGEXP)
    @NotEmpty(message = "{validation.communal.storage.access_domain.required}")
    private String domain;

    private String location = "BrainID";
  }
}
