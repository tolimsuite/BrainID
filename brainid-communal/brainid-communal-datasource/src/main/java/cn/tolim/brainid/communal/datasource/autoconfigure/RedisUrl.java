package cn.tolim.brainid.communal.datasource.autoconfigure;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisDefaultConfig;

import java.net.URI;
import java.net.URISyntaxException;

record RedisUrl(String host, int port, String password, int database) {

    static RedisUrl parse(String url) {
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("spring.redis.url is not a valid URI: " + redact(url), e);
        }
        String scheme = uri.getScheme();
        if (!"redis".equals(scheme)) {
            throw new IllegalArgumentException(
                    "spring.redis.url must use the redis:// scheme but was " + scheme);
        }
        if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "spring.redis.url must not contain a query or fragment: " + redact(url));
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException(
                    "spring.redis.url must contain a host: " + redact(url));
        }
        int port = uri.getPort() == -1 ? RedisDefaultConfig.DEFAULT_PORT : uri.getPort();
        return new RedisUrl(host, port, password(uri.getUserInfo()), database(uri.getPath()));
    }

    private static String password(String userInfo) {
        if (userInfo == null || userInfo.isEmpty()) {
            return "";
        }
        // Redis AUTH takes a bare password, so a user:password prefix keeps only the password part.
        int separator = userInfo.indexOf(':');
        return separator < 0 ? userInfo : userInfo.substring(separator + 1);
    }

    private static int database(String path) {
        if (path == null || path.isEmpty() || "/".equals(path)) {
            return RedisDefaultConfig.DEFAULT_DATABASE;
        }
        String value = path.startsWith("/") ? path.substring(1) : path;
        int database;
        try {
            database = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "spring.redis.url database path must be a non-negative integer but was " + path, e);
        }
        if (database < 0) {
            throw new IllegalArgumentException(
                    "spring.redis.url database path must be a non-negative integer but was " + path);
        }
        return database;
    }

    private static String redact(String url) {
        int schemeEnd = url.indexOf("://");
        int credentialsEnd = url.indexOf('@');
        if (schemeEnd < 0 || credentialsEnd < schemeEnd) {
            return url;
        }
        return url.substring(0, schemeEnd + 3) + "***@" + url.substring(credentialsEnd + 1);
    }
}
