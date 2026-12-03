package cn.tolim.brainid.communal.web.ip.provider;

import cn.tolim.brainid.communal.web.ip.AbstractIpLocation;
import cn.tolim.brainid.communal.web.ip.IpLocation;
import cn.tolim.brainid.communal.web.ip.Region;
import com.maxmind.geoip2.DatabaseReader;
import com.maxmind.geoip2.exception.AddressNotFoundException;
import com.maxmind.geoip2.exception.GeoIp2Exception;
import com.maxmind.geoip2.model.CityResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetAddress;

public class GeoIP2V4 extends AbstractIpLocation implements IpLocation {

    private static final Logger _logger = LoggerFactory.getLogger(GeoIP2V4.class);

    DatabaseReader databaseReader;

    public GeoIP2V4(DatabaseReader databaseReader) {
        this.databaseReader = databaseReader;
    }

    @Override
    public Region region(String ipAddress) {
        try {
            InetAddress inetAddress = InetAddress.getByName(ipAddress);
            CityResponse response = databaseReader.city(inetAddress);
            String country = response.getCountry().getNames().get("zh-CN");
            String state = response.getMostSpecificSubdivision().getNames().get("zh-CN");
            String city = response.getCity().getNames().get("zh-CN");
            return new Region(country, state, city, country + " " + state + " " + city);
        } catch (AddressNotFoundException e) {
            _logger.debug("No GeoIP2 region found for {}", ipAddress);
            return null;
        } catch (IOException | GeoIp2Exception e) {
            _logger.error("Failed to resolve GeoIP2 region for {}", ipAddress, e);
            throw new IllegalStateException("Failed to resolve GeoIP2 region for " + ipAddress, e);
        }
    }

}
