package cn.tolim.brainid.mgt.pojo.update.app;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;

@Data
@Schema(description = "App configuration update request")
public class AppSaveConfigParam implements Serializable {

  @Schema(description = "App ID")
  @NotNull(message = "ID must not be empty")
  private String id;

  @Schema(description = "Template")
  @NotNull(message = "Template must not be empty")
  private String template;

  @Schema(description = "Configuration")
  @NotNull(message = "Configuration must not be empty")
  private Map<String, Object> config;
}
