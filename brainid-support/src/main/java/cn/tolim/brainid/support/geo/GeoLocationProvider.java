package cn.tolim.brainid.support.geo;

import java.io.Serial;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GeoLocationProvider implements Serializable {

  public static final GeoLocationProvider NONE = new GeoLocationProvider("none", "None");

  @Serial private static final long serialVersionUID = -2324351942379881553L;

  private String provider;
  private String name;
}
