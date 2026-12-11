package cn.tolim.brainid.mgt.pojo.save.app;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;

@Data
@Schema(description = "App configuration update request")
public class AppSaveConfigParam implements Serializable {

  @Schema(description = "App ID")
  @NotNull(message = "{validation.mgt.id.required}")
  private String id;

  @Schema(description = "Configuration")
  @NotNull(message = "{validation.mgt.configuration.required}")
  private Map<String, Object> config;
}
