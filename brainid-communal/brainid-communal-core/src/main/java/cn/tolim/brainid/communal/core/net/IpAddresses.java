package cn.tolim.brainid.communal.core.net;

import java.net.InetAddress;

public final class IpAddresses {

    public static byte[] parse(String ip) {
        if (ip == null || ip.isBlank()) {
            throw new IllegalArgumentException("ip must not be blank");
        }
        try {
            return InetAddress.ofLiteral(ip.trim()).getAddress();
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("invalid ip: " + ip, e);
        }
    }

    private IpAddresses() {
    }
}