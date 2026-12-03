package cn.tolim.brainid.communal.web.ip;

public class IpLocationParser extends AbstractIpLocation implements IpLocation {

    IpLocation ipRegionLocal = new IpLocationLocal();

    IpLocation ipLocationOnLine;

    IpLocation ipLocationOffLine;

    boolean isIpLocation;


    public IpLocationParser() {
    }


    public IpLocationParser(boolean isIpLocation, IpLocation ipLocationOnLine, IpLocation ipLocationOffLine) {
        super();
        this.ipLocationOnLine = ipLocationOnLine;
        this.ipLocationOffLine = ipLocationOffLine;
        this.isIpLocation = isIpLocation;
    }

    @Override
    public Region region(String ipAddress) {
        Region region = null;
        if (isIpLocation) {
            region = ipRegionLocal.region(ipAddress);
            if (ipLocationOnLine != null && region == null) {
                region = ipLocationOnLine.region(ipAddress);
            }
            if (ipLocationOffLine != null && region == null) {
                region = ipLocationOffLine.region(ipAddress);
            }
        }
        // Unknown is returned when lookup is disabled or every provider misses.
        return region == null ? new Region("unknown") : region;
    }


}
