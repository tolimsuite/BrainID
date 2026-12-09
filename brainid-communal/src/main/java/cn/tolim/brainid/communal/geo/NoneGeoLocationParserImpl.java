package cn.tolim.brainid.communal.geo;

import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.geo.GeoLocationProvider;

public class NoneGeoLocationParserImpl implements GeoLocationParser {

  @Override
  public GeoLocation getGeoLocation(String remote) {
    return GeoLocation.builder().ip(remote).provider(GeoLocationProvider.NONE).build();
  }
}
