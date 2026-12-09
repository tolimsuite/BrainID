package cn.tolim.brainid.audit.entity;

import cn.tolim.brainid.support.geo.GeoLocationProvider;
import java.io.Serial;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class GeoLocation implements Serializable {

  @Serial private static final long serialVersionUID = -1144169992714000310L;

  public static final String GEO_LOCATION_PROVINCE_CODE = "geo_location.province_code.keyword";

  private String ip;

  private String continentCode;

  private String continentName;

  private String countryCode;

  private String countryName;

  private String provinceCode;

  private String provinceName;

  private String cityCode;

  private String cityName;

  private GeoPoint point;

  private GeoLocationProvider provider;
}
