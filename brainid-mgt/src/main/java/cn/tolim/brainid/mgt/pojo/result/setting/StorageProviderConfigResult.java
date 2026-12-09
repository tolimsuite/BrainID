package cn.tolim.brainid.mgt.pojo.result.setting;

import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.communal.storage.enums.StorageProvider;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Storage configuration response")
public class StorageProviderConfigResult implements Serializable {

  @Serial private static final long serialVersionUID = -2667374916357438335L;

  @Parameter(description = "Provider")
  private StorageProvider provider;

  @Parameter(description = "Enabled")
  private Boolean enabled;

  @Parameter(description = "Configuration")
  private StorageConfig.Config config;
}
