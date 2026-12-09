package cn.tolim.brainid.support.geo;

import java.io.Serial;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeoLocation implements Serializable {

  @Serial private static final long serialVersionUID = 991484919483509517L;

  private String ip;
  private String continentCode;
  private String continentName;
  private String countryCode;
  private String countryName;
  private String provinceCode;
  private String provinceName;
  private String cityCode;
  private String cityName;
  private Double longitude;
  private Double latitude;
  private GeoLocationProvider provider;
}
