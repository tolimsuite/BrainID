package cn.tolim.brainid.protocol.ldap.model;

import java.net.URI;
import java.net.URISyntaxException;

public record LdapServerAddress(String host, int port, boolean useSsl) {

    private static final int LDAP_PORT = 389;
    private static final int LDAPS_PORT = 636;

    public LdapServerAddress {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("host must not be blank");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535 but was " + port);
        }
    }

    public static LdapServerAddress parse(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("ldap url must not be blank");
        }
        URI uri;
        try {
            uri = new URI(url.strip());
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("ldap url is not a valid URI", e);
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.equalsIgnoreCase("ldap") && !scheme.equalsIgnoreCase("ldaps"))) {
            throw new IllegalArgumentException(
                    "ldap url must use the ldap or ldaps scheme: " + redact(uri));
        }
        if (uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null
                || hasNonRootPath(uri)) {
            throw new IllegalArgumentException(
                    "ldap url must not contain user info, a path, a query, or a fragment: " + redact(uri));
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("ldap url must include a host: " + redact(uri));
        }
        if (host.startsWith("[") && host.endsWith("]")) {
            host = host.substring(1, host.length() - 1);
        }
        boolean useSsl = scheme.equalsIgnoreCase("ldaps");
        int port = uri.getPort() == -1 ? (useSsl ? LDAPS_PORT : LDAP_PORT) : uri.getPort();
        return new LdapServerAddress(host, port, useSsl);
    }

    // User info is dropped so credentials embedded in a url never reach an error message.
    private static String redact(URI uri) {
        StringBuilder redacted = new StringBuilder();
        redacted.append(uri.getScheme()).append("://");
        if (uri.getHost() != null) {
            redacted.append(uri.getHost());
            if (uri.getPort() != -1) {
                redacted.append(':').append(uri.getPort());
            }
        }
        return redacted.toString();
    }

    private static boolean hasNonRootPath(URI uri) {
        String path = uri.getRawPath();
        return path != null && !path.isEmpty() && !path.equals("/");
    }
}