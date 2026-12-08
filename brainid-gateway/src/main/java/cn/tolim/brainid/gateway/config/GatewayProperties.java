package cn.tolim.brainid.gateway.config;

import java.net.URI;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("brainid.gateway")
public record GatewayProperties(
        List<Route> routes,
        @DefaultValue("5s") Duration connectTimeout,
        @DefaultValue("30s") Duration responseTimeout) {

    private static final Pattern ROUTE_ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");
    private static final Pattern PATH_PREFIX = Pattern.compile("[A-Za-z0-9._-]+(?:/[A-Za-z0-9._-]+)*");

    public GatewayProperties {
        if (routes == null || routes.isEmpty()) {
            throw new IllegalArgumentException("brainid.gateway.routes must not be empty");
        }
        routes = List.copyOf(routes);
        requirePositive(connectTimeout, "connectTimeout");
        requirePositive(responseTimeout, "responseTimeout");
        Set<String> ids = new HashSet<>();
        Set<String> prefixes = new HashSet<>();
        for (Route route : routes) {
            if (!ids.add(route.id())) {
                throw new IllegalArgumentException("duplicate gateway route id: " + route.id());
            }
            if (!prefixes.add(route.pathPrefix())) {
                throw new IllegalArgumentException("duplicate gateway route path prefix: " + route.pathPrefix());
            }
        }
    }

    public record Route(
            String id,
            String pathPrefix,
            URI upstream,
            @DefaultValue("true") boolean authenticationRequired) {

        public Route {
            if (id == null || !ROUTE_ID.matcher(id).matches()) {
                throw new IllegalArgumentException("gateway route id must match " + ROUTE_ID.pattern() + ": " + id);
            }
            pathPrefix = requirePathPrefix(pathPrefix);
            upstream = requireUpstream(upstream);
        }

        private static String requirePathPrefix(String value) {
            if (value == null || !PATH_PREFIX.matcher(value).matches() || hasTraversalSegment(value)) {
                throw new IllegalArgumentException(
                        "gateway route path prefix must be a relative path using letters, digits,"
                                + " dots, dashes, underscores, and slashes: " + value);
            }
            return value;
        }

        private static boolean hasTraversalSegment(String value) {
            for (String segment : value.split("/", -1)) {
                if (".".equals(segment) || "..".equals(segment)) {
                    return true;
                }
            }
            return false;
        }

        private static URI requireUpstream(URI value) {
            Objects.requireNonNull(value, "gateway route upstream must not be null");
            String scheme = value.getScheme();
            boolean http = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            if (!http || value.getHost() == null || value.getRawUserInfo() != null
                    || value.getRawQuery() != null || value.getRawFragment() != null) {
                throw new IllegalArgumentException(
                        "gateway route upstream must be an absolute http(s) URL without user info, query,"
                                + " or fragment: " + value);
            }
            return value;
        }
    }

    private static void requirePositive(Duration value, String name) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException("brainid.gateway." + name + " must be positive");
        }
    }
}