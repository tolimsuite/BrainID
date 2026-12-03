package cn.tolim.brainid.communal.storage.contract;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;

public final class StorageObjectUrls {

    private StorageObjectUrls() {
    }

    public static String virtualHosted(String endpoint, String bucket, String key) {
        String base = baseUrl(endpoint);
        int schemeEnd = base.indexOf("://") + 3;
        return base.substring(0, schemeEnd)
                + bucket
                + "."
                + base.substring(schemeEnd)
                + "/"
                + encodeKey(key);
    }

    public static String pathStyle(String endpoint, String bucket, String key) {
        return baseUrl(endpoint) + "/" + bucket + "/" + encodeKey(key);
    }

    private static String baseUrl(String endpoint) {
        URI uri = URI.create(endpoint);
        String scheme = uri.getScheme() == null ? "https" : uri.getScheme();
        String host = uri.getHost();
        if (host == null) {
            throw new IllegalArgumentException("endpoint must contain a host: " + endpoint);
        }
        StringBuilder url = new StringBuilder(scheme).append("://").append(host);
        if (uri.getPort() != -1) {
            url.append(':').append(uri.getPort());
        }
        String path = uri.getRawPath();
        if (path != null && !path.isBlank() && !"/".equals(path)) {
            url.append(path.endsWith("/") ? path.substring(0, path.length() - 1) : path);
        }
        return url.toString();
    }

    private static String encodeKey(String key) {
        return Arrays.stream(key.split("/", -1))
                .map(segment -> URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20"))
                .collect(Collectors.joining("/"));
    }
}
