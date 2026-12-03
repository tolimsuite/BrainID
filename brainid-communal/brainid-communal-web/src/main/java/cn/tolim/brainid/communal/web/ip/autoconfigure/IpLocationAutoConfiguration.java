package cn.tolim.brainid.communal.web.ip.autoconfigure;

import cn.tolim.brainid.communal.web.ip.IpLocation;
import cn.tolim.brainid.communal.web.ip.IpLocationParser;
import cn.tolim.brainid.communal.web.ip.provider.GeoIP2V4;
import cn.tolim.brainid.communal.web.ip.provider.Ip2regionV2;
import com.maxmind.geoip2.DatabaseReader;
import org.apache.commons.lang3.StringUtils;
import org.lionsoul.ip2region.xdb.Searcher;
import org.lionsoul.ip2region.xdb.LongByteArray;
import org.lionsoul.ip2region.xdb.Version;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;


@AutoConfiguration
public class IpLocationAutoConfiguration {
    static final Logger _logger = LoggerFactory.getLogger(IpLocationAutoConfiguration.class);

    public Ip2regionV2 ip2regionV2() throws Exception {
        _logger.debug("IpRegion OffLine init...");
        ClassPathResource resource = new ClassPathResource("/ip2region/ip2region.xdb");
        byte[] dbBinStr = StreamUtils.copyToByteArray(resource.getInputStream());
        _logger.debug("ip2region length {}", dbBinStr.length);
        LongByteArray buffer = new LongByteArray();
        buffer.append(dbBinStr);
        Searcher searcher = Searcher.newWithBuffer(Version.IPv4, buffer);
        return new Ip2regionV2(searcher);
    }


    public GeoIP2V4 geoIP2() throws Exception {
        _logger.debug("GeoIP2 OffLine init...");
        ClassPathResource resource = new ClassPathResource("/geoip2/GeoLite2-City.mmdb");
        DatabaseReader databaseReader = new DatabaseReader.Builder(resource.getInputStream()).build();
        return new GeoIP2V4(databaseReader);
    }

    public IpLocation builderIpLocationProvider(String provider) {
        IpLocation ipLocation = null;
        try {
            if (StringUtils.isBlank(provider) || "none".equalsIgnoreCase(provider)) {
                _logger.debug("IpLocation Provider none");
            } else if ("Ip2Region".equalsIgnoreCase(provider)) {
                ipLocation = ip2regionV2();
                _logger.debug("IpLocation Provider Ip2Region");
            } else if ("GeoIp2".equalsIgnoreCase(provider)) {
                ipLocation = geoIP2();
                _logger.debug("IpLocation Provider GeoIp2");
            }
        } catch (Exception e) {
            _logger.error("builder  IpLocation error", e);
        }
        return ipLocation;
    }


    @Bean
    IpLocationParser ipLocationParser(
            @Value("${brainid.login.iplocation:true}") boolean isIplocation,
            @Value("${brainid.login.iplocation.provider:Ip2Region}") String provider) throws Exception {
        return new IpLocationParser(
                isIplocation,
                null,
                builderIpLocationProvider(provider)
        );
    }


}
