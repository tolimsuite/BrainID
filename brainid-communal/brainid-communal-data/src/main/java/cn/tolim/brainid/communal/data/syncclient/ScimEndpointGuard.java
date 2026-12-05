package cn.tolim.brainid.communal.data.syncclient;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.net.BlockedAddresses;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

@Component
public class ScimEndpointGuard {

    private static final String HTTP = "http";
    private static final String HTTPS = "https";

    private final boolean allowPrivate;

    public ScimEndpointGuard(@Value("${brainid.scim.allow-private:false}") boolean allowPrivate) {
        this.allowPrivate = allowPrivate;
    }

    public URI requireAllowed(String endpoint) {
        URI uri = parse(endpoint);
        if (!HTTP.equalsIgnoreCase(uri.getScheme()) && !HTTPS.equalsIgnoreCase(uri.getScheme())) {
            throw new ValidationException("SCIM_ENDPOINT_INVALID",
                    "SCIM endpoint must use http or https: " + endpoint);
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new ValidationException("SCIM_ENDPOINT_INVALID",
                    "SCIM endpoint must name a host: " + endpoint);
        }
        if (uri.getUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new ValidationException("SCIM_ENDPOINT_INVALID",
                    "SCIM endpoint must not contain credentials, a query or a fragment: " + endpoint);
        }
        if (!allowPrivate) {
            requirePublicAddress(host);
        }
        return uri;
    }

    private static URI parse(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            throw new ValidationException("SCIM_ENDPOINT_INVALID", "SCIM endpoint is required");
        }
        String candidate = endpoint.trim();
        while (candidate.endsWith("/")) {
            candidate = candidate.substring(0, candidate.length() - 1);
        }
        try {
            return URI.create(candidate);
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("SCIM_ENDPOINT_INVALID",
                    "SCIM endpoint is not a valid URL: " + endpoint, exception);
        }
    }

    private static void requirePublicAddress(String host) {
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException exception) {
            throw new ValidationException("SCIM_ENDPOINT_UNRESOLVED",
                    "SCIM endpoint host cannot be resolved: " + host, exception);
        }
        for (InetAddress address : addresses) {
            if (isBlockedAddress(address)) {
                throw new ValidationException("SCIM_ENDPOINT_NOT_ALLOWED",
                        "SCIM endpoint must not target a loopback, private, link-local or reserved"
                                + " address: " + host);
            }
        }
    }

    static boolean isBlockedAddress(InetAddress address) {
        return BlockedAddresses.isBlocked(address);
    }
}