package cn.tolim.brainid.communal.protocol.cas.ticket.generator;

import java.net.InetAddress;

public final class InetAddressUtils {

    private InetAddressUtils() {
    }

    public static String getCasServerHostName() {
        try {
            final String hostName = InetAddress.getLocalHost().getCanonicalHostName();
            final int index = hostName.indexOf('.');
            if (index > 0) {
                return hostName.substring(0, index);
            }
            return hostName;
        } catch (final Exception e) {
            throw new IllegalArgumentException("Host name could not be determined automatically.", e);
        }
    }
}
