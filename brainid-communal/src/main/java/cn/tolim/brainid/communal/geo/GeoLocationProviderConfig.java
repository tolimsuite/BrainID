package cn.tolim.brainid.communal.geo;

import cn.tolim.brainid.support.geo.GeoLocationProvider;
import cn.tolim.brainid.support.i18n.Messages;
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

  @NotNull(message = "{validation.communal.geo_location.platform.required}")
  private GeoLocationProvider provider;

  private GeoLocationConfig config;

  @Data
  public static class GeoLocationConfig implements Serializable {
    @Serial private static final long serialVersionUID = 5611656522133230183L;
  }
}
