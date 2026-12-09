package cn.tolim.brainid.communal.storage;

import static cn.tolim.brainid.communal.storage.impl.AliYunOssStorage.URL_REGEXP;

import cn.tolim.brainid.communal.storage.enums.StorageProvider;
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

  @NotEmpty(message = "Platform type is required")
  private StorageProvider provider;

  private Config config;

  @Data
  public static class Config {

    @URL(message = "Invalid access domain format", regexp = URL_REGEXP)
    @NotEmpty(message = "Access domain is required")
    private String domain;

    private String location = "BrainID";
  }
}
