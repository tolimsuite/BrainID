package cn.tolim.brainid.communal.datasource.autoconfigure;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisDefaultConfig;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "spring.redis")
public record RedisProperties(
        String url,
        String host,
        int port,
        String password,
        int database,
        Sentinel sentinel,
        Cluster cluster) {

    public RedisProperties {
        // The binder supplies null or zero for absent properties; normalize once so callers never re-check.
        host = host == null || host.isBlank() ? RedisDefaultConfig.DEFAULT_ADDRESS : host;
        port = port <= 0 ? RedisDefaultConfig.DEFAULT_PORT : port;
        password = password == null ? "" : password;
        database = database < 0 ? RedisDefaultConfig.DEFAULT_DATABASE : database;
        sentinel = sentinel == null ? new Sentinel(null, List.of()) : sentinel;
        cluster = cluster == null ? new Cluster(List.of()) : cluster;
    }

    public RedisProperties resolve() {
        if (!cluster.nodes().isEmpty()) {
            throw new UnsupportedOperationException(
                    "Redis cluster mode is not supported; remove spring.redis.cluster.nodes and configure spring.redis.sentinel.* or spring.redis.host");
        }
        if (sentinel.configured()) {
            validateSentinel();
            return this;
        }
        if (url == null || url.isBlank()) {
            return this;
        }
        RedisUrl parsed = RedisUrl.parse(url);
        String resolvedPassword = parsed.password().isEmpty() ? password : parsed.password();
        return new RedisProperties(
                null, parsed.host(), parsed.port(), resolvedPassword, parsed.database(), sentinel, cluster);
    }

    private void validateSentinel() {
        if (sentinel.master() == null || sentinel.master().isBlank()) {
            throw new IllegalArgumentException(
                    "spring.redis.sentinel.master is required when spring.redis.sentinel.nodes is configured");
        }
        if (sentinel.nodes().isEmpty()) {
            throw new IllegalArgumentException(
                    "spring.redis.sentinel.nodes is required when spring.redis.sentinel.master is configured");
        }
        if (url != null && !url.isBlank()) {
            throw new IllegalArgumentException(
                    "spring.redis.url cannot be combined with spring.redis.sentinel.master");
        }
        sentinel.nodes().forEach(RedisProperties::validateSentinelNode);
    }

    private static void validateSentinelNode(String node) {
        int separator = node.lastIndexOf(':');
        if (separator <= 0 || separator == node.length() - 1) {
            throw new IllegalArgumentException(
                    "spring.redis.sentinel.nodes entry must be host:port but was " + node);
        }
        int nodePort;
        try {
            nodePort = Integer.parseInt(node.substring(separator + 1));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "spring.redis.sentinel.nodes entry must be host:port but was " + node, e);
        }
        if (nodePort <= 0 || nodePort > 65535) {
            throw new IllegalArgumentException(
                    "spring.redis.sentinel.nodes entry must use a port between 1 and 65535 but was " + node);
        }
    }

    public record Sentinel(String master, List<String> nodes) {
        public Sentinel {
            nodes = nodes == null ? List.of() : nodes.stream()
                    .map(String::trim)
                    .filter(node -> !node.isEmpty())
                    .toList();
        }

        boolean configured() {
            return (master != null && !master.isBlank()) || !nodes.isEmpty();
        }
    }

    public record Cluster(List<String> nodes) {
        public Cluster {
            nodes = nodes == null ? List.of() : List.copyOf(nodes);
        }
    }
}
