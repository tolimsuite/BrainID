package cn.tolim.brainid.communal.context.client;

import java.util.Optional;

import cn.tolim.brainid.communal.core.net.IpAddresses;

public final class ClientAddresses {

    public static Optional<String> fromXForwardedFor(String header) {
        if (header == null || header.isBlank()) {
            return Optional.empty();
        }
        for (String candidate : header.split(",")) {
            String address = hostLiteral(candidate.strip());
            if (address != null) {
                return Optional.of(address);
            }
        }
        return Optional.empty();
    }

    // proxies append :port to IPv4 entries and wrap IPv6 literals in brackets, so unwrap before validating
    private static String hostLiteral(String entry) {
        if (entry.isEmpty()) {
            return null;
        }
        if (entry.startsWith("[")) {
            int closingBracket = entry.indexOf(']');
            if (closingBracket < 0) {
                return null;
            }
            String suffix = entry.substring(closingBracket + 1);
            String literal = entry.substring(1, closingBracket);
            return (suffix.isEmpty() || isPortSuffix(suffix)) && isLiteral(literal) ? literal : null;
        }
        if (isLiteral(entry)) {
            return entry;
        }
        int colon = entry.lastIndexOf(':');
        if (colon <= 0) {
            return null;
        }
        String host = entry.substring(0, colon);
        return isPortSuffix(entry.substring(colon)) && isLiteral(host) ? host : null;
    }

    private static boolean isPortSuffix(String suffix) {
        if (suffix.length() < 2 || suffix.charAt(0) != ':') {
            return false;
        }
        String digits = suffix.substring(1);
        if (digits.length() > 5) {
            return false;
        }
        int port = 0;
        for (int index = 0; index < digits.length(); index++) {
            char character = digits.charAt(index);
            if (character < '0' || character > '9') {
                return false;
            }
            port = port * 10 + (character - '0');
        }
        return port >= 1 && port <= 65535;
    }

    private static boolean isLiteral(String address) {
        try {
            IpAddresses.parse(address);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private ClientAddresses() {
    }
}