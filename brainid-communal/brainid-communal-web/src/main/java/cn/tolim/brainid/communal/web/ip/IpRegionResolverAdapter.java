package cn.tolim.brainid.communal.web.ip;

import cn.tolim.brainid.communal.data.risk.IpRegionResolver;

public class IpRegionResolverAdapter implements IpRegionResolver {

    private final IpLocationParser ipLocationParser;

    public IpRegionResolverAdapter(IpLocationParser ipLocationParser) {
        this.ipLocationParser = ipLocationParser;
    }

    @Override
    public RegionSnapshot region(String ipAddress) {
        Region region = ipLocationParser.region(ipAddress);
        return new RegionSnapshot(region.getCountry(), region.getProvince(), region.getCity());
    }
}