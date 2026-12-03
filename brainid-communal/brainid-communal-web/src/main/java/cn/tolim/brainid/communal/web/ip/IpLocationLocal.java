package cn.tolim.brainid.communal.web.ip;


public class IpLocationLocal extends AbstractIpLocation implements IpLocation {

    @Override
    public Region region(String ipAddress) {
        if ("127.0.0.1".equals(ipAddress) || "0:0:0:0:0:0:0:1".equals(ipAddress)) {
            return new Region("local");
        }
        return null;
    }
}
