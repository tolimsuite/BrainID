package cn.tolim.brainid.communal.protocol.cas.endpoint;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.core.http.HttpUtils;
import org.apache.commons.lang3.StringUtils;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

public final class CasProxyCallbackValidator {

    private CasProxyCallbackValidator() {
    }

    public static URI validate(String pgtUrl, AppsCasDetails casDetails) {
        if (StringUtils.isBlank(pgtUrl) || casDetails == null) {
            throw new SecurityException("CAS proxy callback is missing.");
        }
        try {
            URI callback = new URI(pgtUrl).normalize();
            if (!callback.isAbsolute()
                    || callback.getHost() == null
                    || callback.getUserInfo() != null
                    || callback.getFragment() != null
                    || callback.getQuery() != null
                    || !"https".equalsIgnoreCase(callback.getScheme())) {
                throw new SecurityException("CAS proxy callback URL is not allowed.");
            }
            URI service = registeredUri(casDetails.getService());
            URI registeredCallback = registeredUri(casDetails.getCallbackUrl());
            if (!matchesRegisteredUri(callback, service)
                    && !matchesRegisteredUri(callback, registeredCallback)) {
                throw new SecurityException("CAS proxy callback is not registered for this service.");
            }
            return callback;
        } catch (URISyntaxException | IllegalArgumentException e) {
            throw new SecurityException("CAS proxy callback URL is malformed.", e);
        }
    }

    public static String validateTargetService(String targetService) {
        if (StringUtils.isBlank(targetService)) {
            throw new SecurityException("CAS proxy target service is missing.");
        }
        try {
            URI target = new URI(targetService).normalize();
            if (!target.isAbsolute()
                    || target.getHost() == null
                    || target.getUserInfo() != null
                    || target.getFragment() != null
                    || (!"https".equalsIgnoreCase(target.getScheme())
                    && !"http".equalsIgnoreCase(target.getScheme()))) {
                throw new SecurityException("CAS proxy target service URL is not allowed.");
            }
            return HttpUtils.requestUrl(target.toString());
        } catch (URISyntaxException | IllegalArgumentException e) {
            throw new SecurityException("CAS proxy target service URL is malformed.", e);
        }
    }

    private static URI registeredUri(String value) throws URISyntaxException, SecurityException {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        URI uri = new URI(value).normalize();
        if (!uri.isAbsolute() || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new SecurityException("Registered CAS service URL is not allowed.");
        }
        return uri;
    }

    private static boolean matchesRegisteredUri(URI callback, URI registered) {
        return registered != null
                && callback.getHost().equalsIgnoreCase(registered.getHost())
                && callback.getScheme().equalsIgnoreCase(registered.getScheme())
                && effectivePort(callback) == effectivePort(registered)
                && normalizedPath(callback).equals(normalizedPath(registered));
    }

    private static String normalizedPath(URI uri) {
        return uri.getPath() == null ? "" : uri.getPath();
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        return "https".equals(uri.getScheme().toLowerCase(Locale.ROOT)) ? 443 : 80;
    }
}
