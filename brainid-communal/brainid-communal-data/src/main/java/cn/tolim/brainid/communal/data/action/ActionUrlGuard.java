package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.net.BlockedAddresses;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Locale;

final class ActionUrlGuard {

    private static final String FAILURE_CODE = "ACTION_HOOK_FAILED";

    private ActionUrlGuard() {
    }

    // Every resolved address is checked because one public record can hide an internal address.
    static void requireAllowed(String endpoint, boolean allowPrivate) {
        URI uri = parse(endpoint);
        if (allowPrivate) {
            return;
        }
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(uri.getHost());
        } catch (UnknownHostException exception) {
            throw new ValidationException(FAILURE_CODE,
                    "Action endpoint host cannot be resolved: " + uri.getHost(), exception);
        }
        for (InetAddress address : addresses) {
            if (isInternal(address)) {
                throw new ValidationException(FAILURE_CODE,
                        "Action endpoint resolves to an internal address: "
                                + address.getHostAddress());
            }
        }
    }

    private static URI parse(String endpoint) {
        URI uri;
        try {
            uri = new URI(endpoint == null ? "" : endpoint.trim());
        } catch (URISyntaxException exception) {
            throw new ValidationException(FAILURE_CODE, "Action endpoint is not a valid URL",
                    exception);
        }
        String scheme = uri.getScheme() == null
                ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new ValidationException(FAILURE_CODE,
                    "Action endpoint must use http or https: " + endpoint);
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new ValidationException(FAILURE_CODE,
                    "Action endpoint has no host: " + endpoint);
        }
        return uri;
    }

    private static boolean isInternal(InetAddress address) {
        return BlockedAddresses.isBlocked(address);
    }
}