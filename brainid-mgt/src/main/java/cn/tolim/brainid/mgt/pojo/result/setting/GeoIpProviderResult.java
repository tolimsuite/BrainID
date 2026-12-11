package cn.tolim.brainid.mgt.pojo.result.setting;

import cn.tolim.brainid.communal.geo.GeoLocationProviderConfig;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Get geolocation provider configuration")
public class GeoIpProviderResult implements Serializable {
  @Serial private static final long serialVersionUID = -6723117700517052520L;

  @Schema(description = "Geolocation provider")
  @NotNull(message = "{validation.mgt.geo_provider.required}")
  private String provider;

  @Schema(description = "Configuration")
  private GeoLocationProviderConfig.GeoLocationConfig config;

  @Schema(description = "Enabled")
  private Boolean enabled;
}
