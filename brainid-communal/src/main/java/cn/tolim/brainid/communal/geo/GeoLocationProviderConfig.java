package cn.tolim.brainid.communal.geo;

import cn.tolim.brainid.support.geo.GeoLocationProvider;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
public class GeoLocationProviderConfig {

  public GeoLocationProviderConfig() {}

  public GeoLocationProviderConfig(GeoLocationProvider provider, GeoLocationConfig config) {
    this.provider = provider;
    this.config = config;
  }

  @NotNull(message = "Platform is required")
  private GeoLocationProvider provider;

  private GeoLocationConfig config;

  @Data
  public static class GeoLocationConfig implements Serializable {
    @Serial private static final long serialVersionUID = 5611656522133230183L;
  }
}
