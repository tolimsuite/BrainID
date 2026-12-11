package cn.tolim.brainid.mgt.pojo.save.setting;

import cn.tolim.brainid.communal.storage.enums.StorageProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;

@Data
@Schema(description = "Storage configuration save request")
public class StorageConfigSaveParam implements Serializable {
  @Serial private static final long serialVersionUID = -6723117700517052520L;

  @NotNull(message = "{validation.mgt.storage_provider.required}")
  @Schema(description = "Storage provider")
  private StorageProvider provider;

  @NotNull(message = "{validation.mgt.storage_config.required}")
  @Schema(description = "Configuration JSON")
  private Map<String, Object> config;
}
