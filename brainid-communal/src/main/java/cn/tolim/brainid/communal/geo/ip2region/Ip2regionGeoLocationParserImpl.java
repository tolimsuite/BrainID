package cn.tolim.brainid.communal.geo.ip2region;

import cn.tolim.brainid.communal.geo.District;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.geo.GeoLocationProvider;
import cn.tolim.brainid.support.i18n.Messages;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.lionsoul.ip2region.xdb.LongByteArray;
import org.lionsoul.ip2region.xdb.Searcher;
import org.lionsoul.ip2region.xdb.Version;
import org.springframework.beans.factory.DisposableBean;

@Slf4j
public class Ip2regionGeoLocationParserImpl implements GeoLocationParser, DisposableBean {

  public static final GeoLocationProvider IP2REGION =
      new GeoLocationProvider("default", "ip2region");

  private static final String DEFAULT_XDB_PATH = "/ip2region/ip2region.xdb";

  private final Searcher searcher;

  public Ip2regionGeoLocationParserImpl() throws IOException {
    try (InputStream in =
        Objects.requireNonNull(
            getClass().getResourceAsStream(DEFAULT_XDB_PATH), "XDB must not be null")) {
      log.info(Messages.get("log.communal.ip2region.searcher_created"));
      LongByteArray buffer = new LongByteArray();
      buffer.append(in.readAllBytes());
      searcher = Searcher.newWithBuffer(Version.IPv4, buffer);
    }
  }

  @Override
  public GeoLocation getGeoLocation(String remote) {
    try {
      return buildGeoLocation(remote, searcher.search(remote));
    } catch (Exception e) {
      log.error(Messages.get("log.communal.ip2region.search_failed", remote), e);
      return GeoLocation.builder().provider(IP2REGION).ip(remote).build();
    }
  }

  private GeoLocation buildGeoLocation(String remote, String region) {
    String[] geo = region.split("\\|");
    String countryName = geo[0];
    String provinceName = geo[2];
    String cityName = geo[3];
    return GeoLocation.builder()
        .provider(IP2REGION)
        .ip(remote)
        .countryName(countryName)
        .provinceCode(District.getProvinceCode(provinceName))
        .provinceName(provinceName)
        .cityCode(District.getCityCode(cityName))
        .cityName(cityName)
        .build();
  }

  @Override
  public void destroy() throws Exception {
    if (searcher != null) {
      searcher.close();
    }
  }
}
