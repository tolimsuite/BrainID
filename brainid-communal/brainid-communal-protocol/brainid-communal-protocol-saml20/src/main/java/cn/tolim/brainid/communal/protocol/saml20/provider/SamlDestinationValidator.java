package cn.tolim.brainid.communal.protocol.saml20.provider;

import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.xml.security.SecurityException;
import org.springframework.security.web.util.UrlUtils;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

final class SamlDestinationValidator {

    private SamlDestinationValidator() {
    }

    static URI validate(String destination, HttpServletRequest request) throws SecurityException {
        if (StringUtils.isBlank(destination)) {
            throw new SecurityException("SAML logout destination is missing.");
        }
        try {
            URI destinationUri = new URI(destination);
            URI requestUri = new URI(UrlUtils.buildFullRequestUrl(request));
            if (!destinationUri.isAbsolute()
                    || destinationUri.getHost() == null
                    || destinationUri.getUserInfo() != null
                    || destinationUri.getFragment() != null
                    || destinationUri.getQuery() != null) {
                throw new SecurityException("SAML logout destination is not allowed.");
            }
            String scheme = destinationUri.getScheme().toLowerCase(Locale.ROOT);
            if (!"https".equals(scheme) && !"http".equals(scheme)) {
                throw new SecurityException("SAML logout destination scheme is not allowed.");
            }
            if (!scheme.equalsIgnoreCase(requestUri.getScheme())
                    || !destinationUri.getHost().equalsIgnoreCase(requestUri.getHost())
                    || effectivePort(destinationUri) != effectivePort(requestUri)
                    || !normalizedPath(destinationUri).equals(normalizedPath(requestUri))) {
                throw new SecurityException("SAML logout destination does not match the recipient.");
            }
            return destinationUri;
        } catch (URISyntaxException | IllegalArgumentException e) {
            throw new SecurityException("SAML logout destination is malformed.", e);
        }
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private static String normalizedPath(URI uri) {
        String path = uri.getPath();
        if (path == null || path.isEmpty()) {
            return "/";
        }
        return path.length() > 1 && path.endsWith("/")
                ? path.substring(0, path.length() - 1)
                : path;
    }
}
