package cn.tolim.brainid.communal.data.net;

import java.net.InetAddress;

public final class BlockedAddresses {

    private static final int IPV4_MAPPED_MARKER = 0xff;

    private BlockedAddresses() {
    }

    // Outbound integrations must never reach an address that belongs to the host, its network or a
    // reserved range; the list covers the ranges a DNS record can point at.
    public static boolean isBlocked(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] raw = address.getAddress();
        if (raw.length == 4) {
            return isBlockedIpv4(raw);
        }
        byte[] mapped = ipv4OfMapped(raw);
        if (mapped != null) {
            return isBlockedIpv4(mapped);
        }
        return isUniqueLocalIpv6(raw);
    }

    private static boolean isBlockedIpv4(byte[] raw) {
        int first = raw[0] & 0xff;
        int second = raw[1] & 0xff;
        // 0.0.0.0/8 this network, 100.64.0.0/10 carrier-grade NAT, 198.18.0.0/15 benchmarking.
        return first == 0
                || (first == 100 && second >= 64 && second <= 127)
                || (first == 198 && (second == 18 || second == 19));
    }

    private static boolean isUniqueLocalIpv6(byte[] raw) {
        // fc00::/7 is unique local but java.net only reports the deprecated fec0::/10 as site local.
        return raw.length == 16 && (raw[0] & 0xfe) == 0xfc;
    }

    private static byte[] ipv4OfMapped(byte[] raw) {
        if (raw.length != 16) {
            return null;
        }
        for (int index = 0; index < 10; index++) {
            if (raw[index] != 0) {
                return null;
            }
        }
        if ((raw[10] & 0xff) != IPV4_MAPPED_MARKER || (raw[11] & 0xff) != IPV4_MAPPED_MARKER) {
            return null;
        }
        return new byte[]{raw[12], raw[13], raw[14], raw[15]};
    }
}