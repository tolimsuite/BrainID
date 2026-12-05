package cn.tolim.brainid.communal.data.risk;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.regex.Pattern;

public final class CidrMatcher {

    private static final Pattern IPV4_LITERAL = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");
    private static final Pattern IPV6_LITERAL = Pattern.compile("[0-9a-fA-F:.]+");
    private static final Pattern PREFIX_LITERAL = Pattern.compile("\\d{1,3}");
    private static final String IPV4_MAPPED_PREFIX = "::ffff:";
    private static final int IPV4_BYTES = 4;
    private static final int IPV6_BYTES = 16;

    private CidrMatcher() {
    }

    public static Cidr parse(String cidr) {
        if (cidr == null || cidr.isBlank()) {
            throw new IllegalArgumentException("CIDR must not be blank");
        }
        String value = cidr.trim();
        int slash = value.indexOf('/');
        String address = slash < 0 ? value : value.substring(0, slash);
        byte[] network = literalBytes(address);
        int maxBits = network.length * 8;
        int prefixBits = slash < 0 ? maxBits : parsePrefixBits(value.substring(slash + 1), maxBits, value);
        return new Cidr(network, prefixBits);
    }

    public static boolean isValid(String cidr) {
        if (cidr == null || cidr.isBlank()) {
            return false;
        }
        try {
            parse(cidr);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public static byte[] literalBytes(String address) {
        if (address == null || address.isBlank()) {
            throw new IllegalArgumentException("IP address must not be blank");
        }
        String value = address.trim();
        byte[] ipv4 = ipv4Bytes(value);
        if (ipv4 != null) {
            return ipv4;
        }
        byte[] mapped = ipv4MappedBytes(value);
        if (mapped != null) {
            return mapped;
        }
        byte[] ipv6 = ipv6Bytes(value);
        if (ipv6 != null) {
            return ipv6;
        }
        throw new IllegalArgumentException(
                "IP address is not an IPv4 or IPv6 literal: " + address);
    }

    private static byte[] ipv4MappedBytes(String value) {
        String lowered = value.toLowerCase(Locale.ROOT);
        if (!lowered.startsWith(IPV4_MAPPED_PREFIX)) {
            return null;
        }
        return ipv4Bytes(value.substring(IPV4_MAPPED_PREFIX.length()));
    }

    private static int parsePrefixBits(String value, int maxBits, String cidr) {
        String prefix = value.trim();
        if (!PREFIX_LITERAL.matcher(prefix).matches()) {
            throw new IllegalArgumentException("CIDR prefix is not a number: " + cidr);
        }
        int prefixBits = Integer.parseInt(prefix);
        if (prefixBits > maxBits) {
            throw new IllegalArgumentException(
                    "CIDR prefix exceeds " + maxBits + " bits: " + cidr);
        }
        return prefixBits;
    }

    private static byte[] ipv4Bytes(String value) {
        if (!IPV4_LITERAL.matcher(value).matches()) {
            return null;
        }
        String[] parts = value.split("\\.");
        byte[] bytes = new byte[IPV4_BYTES];
        for (int index = 0; index < parts.length; index++) {
            int octet = Integer.parseInt(parts[index]);
            if (octet > 255) {
                return null;
            }
            bytes[index] = (byte) octet;
        }
        return bytes;
    }

    private static byte[] ipv6Bytes(String value) {
        if (!value.contains(":") || !IPV6_LITERAL.matcher(value).matches()) {
            return null;
        }
        try {
            InetAddress address = InetAddress.getByName(value);
            if (address instanceof Inet6Address && address.getAddress().length == IPV6_BYTES) {
                return address.getAddress();
            }
            return null;
        } catch (UnknownHostException exception) {
            return null;
        }
    }

    public record Cidr(byte[] network, int prefixBits) {

        public boolean matches(byte[] candidate) {
            if (candidate == null || candidate.length != network.length) {
                return false;
            }
            int fullBytes = prefixBits / 8;
            for (int index = 0; index < fullBytes; index++) {
                if (network[index] != candidate[index]) {
                    return false;
                }
            }
            int remainderBits = prefixBits % 8;
            if (remainderBits == 0) {
                return true;
            }
            int mask = 0xFF << (8 - remainderBits);
            return (network[fullBytes] & mask) == (candidate[fullBytes] & mask);
        }

        public boolean matches(String clientAddress) {
            return matches(clientBytes(clientAddress));
        }
    }

    public static byte[] clientBytes(String clientAddress) {
        byte[] bytes = literalBytes(clientAddress);
        if (bytes.length != IPV6_BYTES) {
            return bytes;
        }
        // IPv4-mapped clients arrive as 16-byte addresses and must still match IPv4 rules.
        for (int index = 0; index < 10; index++) {
            if (bytes[index] != 0) {
                return bytes;
            }
        }
        if ((bytes[10] & 0xFF) != 0xFF || (bytes[11] & 0xFF) != 0xFF) {
            return bytes;
        }
        return new byte[]{bytes[12], bytes[13], bytes[14], bytes[15]};
    }
}