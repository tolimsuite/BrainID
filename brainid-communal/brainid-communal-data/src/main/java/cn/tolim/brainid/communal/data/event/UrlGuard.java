package cn.tolim.brainid.communal.data.event;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.net.BlockedAddresses;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.List;

public final class UrlGuard {

    public interface HostResolver {
        List<InetAddress> resolve(String host) throws UnknownHostException;
    }

    private static final String HTTP = "http";

    private static final String HTTPS = "https";

    private final HostResolver resolver;
    private final boolean allowPrivate;

    public UrlGuard(HostResolver resolver, boolean allowPrivate) {
        this.resolver = resolver;
        this.allowPrivate = allowPrivate;
    }

    public void validate(String url) {
        URI uri;
        try {
            uri = new URI(url.trim());
        } catch (URISyntaxException exception) {
            throw new ValidationException("WEBHOOK_URL_INVALID",
                    "Webhook URL is not a valid URI: " + url, exception);
        }
        String scheme = uri.getScheme();
        if (scheme == null
                || !(HTTP.equalsIgnoreCase(scheme) || HTTPS.equalsIgnoreCase(scheme))) {
            throw new ValidationException("WEBHOOK_URL_INVALID",
                    "Webhook URL must use http or https: " + url);
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new ValidationException("WEBHOOK_URL_INVALID",
                    "Webhook URL must contain a host: " + url);
        }
        if (allowPrivate) {
            return;
        }
        List<InetAddress> addresses;
        try {
            addresses = resolver.resolve(host);
        } catch (UnknownHostException exception) {
            throw new ValidationException("WEBHOOK_URL_INVALID",
                    "Webhook host cannot be resolved: " + host, exception);
        }
        for (InetAddress address : addresses) {
            if (isForbidden(address)) {
                throw new ValidationException("WEBHOOK_URL_FORBIDDEN",
                        "Webhook URL resolves to a loopback, private, link-local or reserved address: "
                                + host);
            }
        }
    }

    static boolean isForbidden(InetAddress address) {
        return BlockedAddresses.isBlocked(address);
    }
}