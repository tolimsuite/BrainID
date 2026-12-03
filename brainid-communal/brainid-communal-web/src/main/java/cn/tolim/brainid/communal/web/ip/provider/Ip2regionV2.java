package cn.tolim.brainid.communal.web.ip.provider;

import cn.tolim.brainid.communal.web.ip.AbstractIpLocation;
import cn.tolim.brainid.communal.web.ip.IpLocation;
import cn.tolim.brainid.communal.web.ip.Region;
import org.lionsoul.ip2region.xdb.InetAddressException;
import org.lionsoul.ip2region.xdb.Searcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Ip2regionV2 extends AbstractIpLocation implements IpLocation {

    private static final Logger _logger = LoggerFactory.getLogger(Ip2regionV2.class);

    Searcher searcher;
    ;

    public Ip2regionV2(Searcher searcher) {
        this.searcher = searcher;
    }

    @Override
    public Region region(String ipAddress) {
        try {
            String regionAddr = searcher.search(ipAddress);
            if (regionAddr == null || regionAddr.isBlank()) {
                _logger.debug("No ip2region record found for {}", ipAddress);
                return null;
            }
            if (regionAddr.indexOf("内网IP") > -1) {
                return new Region("内网IP");
            }
            String[] regionAddrs = regionAddr.split("\\|");
            return new Region(regionAddrs[0], regionAddrs[2], regionAddrs[3], regionAddrs[0] + regionAddrs[2] + regionAddrs[3]);
        } catch (Exception e) {
            if (e instanceof InetAddressException) {
                _logger.error("Invalid IP address for ip2region lookup: {}", ipAddress, e);
                throw new IllegalArgumentException("Invalid IP address for ip2region lookup: " + ipAddress, e);
            }
            _logger.error("Failed to resolve ip2region record for {}", ipAddress, e);
            throw new IllegalStateException("Failed to resolve ip2region record for " + ipAddress, e);
        }
    }

}
