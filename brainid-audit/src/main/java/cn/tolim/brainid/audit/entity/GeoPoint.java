package cn.tolim.brainid.audit.entity;

import java.util.Objects;
import lombok.Getter;

@Getter
public class GeoPoint {

  private double lat;
  private double lon;

  private GeoPoint() {}

  public GeoPoint(double latitude, double longitude) {
    this.lat = latitude;
    this.lon = longitude;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    GeoPoint geoPoint = (GeoPoint) o;
    return Double.compare(geoPoint.lat, lat) == 0 && Double.compare(geoPoint.lon, lon) == 0;
  }

  @Override
  public int hashCode() {
    return Objects.hash(lat, lon);
  }

  @Override
  public String toString() {
    return "GeoPoint{" + "lat=" + lat + ", lon=" + lon + '}';
  }
}
