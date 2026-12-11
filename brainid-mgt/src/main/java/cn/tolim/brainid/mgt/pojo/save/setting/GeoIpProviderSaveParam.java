package cn.tolim.brainid.mgt.pojo.save.setting;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;

@Data
@Schema(description = "Geolocation provider save request")
public class GeoIpProviderSaveParam implements Serializable {
  @Serial private static final long serialVersionUID = -6723117700517052520L;

  @Schema(description = "Geolocation provider")
  @NotNull(message = "{validation.mgt.geo_provider.required}")
  private String provider;

  @Schema(description = "Configuration")
  private Map<String, Object> config;
}
