package cn.tolim.brainid.communal.core.ipregion;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

import cn.tolim.brainid.communal.core.net.IpAddresses;
import org.lionsoul.ip2region.xdb.InetAddressException;
import org.lionsoul.ip2region.xdb.Searcher;
import org.lionsoul.ip2region.xdb.Version;

public final class IpRegionResolver {

    private static final String IPV4_RESOURCE = "ip2region/ip2region_v4.xdb";
    private static final String IPV6_RESOURCE = "ip2region/ip2region_v6.xdb";

    // constructed once, immutable afterwards, and safe for concurrent searches
    private final Searcher ipv4Searcher;
    private final Searcher ipv6Searcher;

    private IpRegionResolver(Searcher ipv4Searcher, Searcher ipv6Searcher) {
        this.ipv4Searcher = ipv4Searcher;
        this.ipv6Searcher = ipv6Searcher;
    }

    public static IpRegionResolver fromClasspath() {
        return new IpRegionResolver(
                load(Version.IPv4, IPV4_RESOURCE),
                load(Version.IPv6, IPV6_RESOURCE));
    }

    public Optional<IpRegion> resolve(String ip) {
        byte[] ipBytes = IpAddresses.parse(ip);
        Searcher searcher = ipBytes.length == 4 ? ipv4Searcher : ipv6Searcher;
        String regionText;
        try {
            regionText = searcher.search(ipBytes);
        } catch (IOException | InetAddressException e) {
            throw new IllegalStateException("ip2region search failed for " + ip, e);
        }
        if (regionText == null || regionText.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(parse(regionText));
    }

    private static Searcher load(Version version, String resource) {
        InputStream input = IpRegionResolver.class.getClassLoader().getResourceAsStream(resource);
        if (input == null) {
            throw new IllegalStateException(resource + " is missing from the classpath");
        }
        try (input) {
            return Searcher.newWithBuffer(version, Searcher.loadContentFromInputStream(input));
        } catch (IOException e) {
            throw new IllegalStateException("cannot load " + resource, e);
        }
    }

    private static IpRegion parse(String regionText) {
        String[] parts = regionText.split("\\|", -1);
        if (parts.length != 5) {
            throw new IllegalStateException("unexpected ip2region response: " + regionText);
        }
        return new IpRegion(parts[0], parts[1], parts[2], parts[3], parts[4]);
    }
}