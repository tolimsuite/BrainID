package cn.tolim.brainid.communal.datasource.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedisPropertiesTest {

    private static RedisProperties bind(Map<String, String> values) {
        return new Binder(new MapConfigurationPropertySource(values))
                .bind("spring.redis", Bindable.of(RedisProperties.class))
                .orElseThrow(() -> new IllegalStateException(
                        "spring.redis properties were not bound from " + values.keySet()));
    }

    @Test
    void defaultsHostPortPasswordAndDatabase() {
        RedisProperties resolved = bind(Map.of("spring.redis.host", "redis.internal")).resolve();

        assertThat(resolved.host()).isEqualTo("redis.internal");
        assertThat(resolved.port()).isEqualTo(6379);
        assertThat(resolved.password()).isEmpty();
        assertThat(resolved.database()).isZero();
        assertThat(resolved.sentinel().master()).isNull();
        assertThat(resolved.sentinel().nodes()).isEmpty();
    }

    @Test
    void usesLocalhostWhenHostIsAbsent() {
        RedisProperties resolved =
                new RedisProperties(null, null, 0, null, 0, null, null).resolve();

        assertThat(resolved.host()).isEqualTo("localhost");
        assertThat(resolved.port()).isEqualTo(6379);
        assertThat(resolved.password()).isEmpty();
    }

    @Test
    void bindsCommaSeparatedSentinelNodes() {
        RedisProperties resolved = bind(Map.of(
                "spring.redis.sentinel.master", "mymaster",
                "spring.redis.sentinel.nodes", "10.0.0.1:26379, 10.0.0.2:26379")).resolve();

        assertThat(resolved.sentinel().master()).isEqualTo("mymaster");
        assertThat(resolved.sentinel().nodes())
                .containsExactly("10.0.0.1:26379", "10.0.0.2:26379");
    }

    @Test
    void parsesUrlIntoConnectionSettings() {
        RedisProperties resolved = bind(
                Map.of("spring.redis.url", "redis://:secret@redis.internal:6380/2")).resolve();

        assertThat(resolved.host()).isEqualTo("redis.internal");
        assertThat(resolved.port()).isEqualTo(6380);
        assertThat(resolved.password()).isEqualTo("secret");
        assertThat(resolved.database()).isEqualTo(2);
    }

    @Test
    void parsesUrlWithoutCredentialsAndDatabase() {
        RedisProperties resolved =
                bind(Map.of("spring.redis.url", "redis://redis.internal")).resolve();

        assertThat(resolved.host()).isEqualTo("redis.internal");
        assertThat(resolved.port()).isEqualTo(6379);
        assertThat(resolved.password()).isEmpty();
        assertThat(resolved.database()).isZero();
    }

    @Test
    void keepsConfiguredPasswordWhenUrlHasNoCredentials() {
        RedisProperties resolved = bind(Map.of(
                "spring.redis.url", "redis://redis.internal:6380/0",
                "spring.redis.password", "configured-secret")).resolve();

        assertThat(resolved.password()).isEqualTo("configured-secret");
    }

    @Test
    void rejectsNonRedisUrlScheme() {
        RedisProperties properties =
                bind(Map.of("spring.redis.url", "rediss://redis.internal:6380"));

        assertThatThrownBy(properties::resolve)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("redis://")
                .hasMessageContaining("rediss");
    }

    @Test
    void rejectsUrlWithNonNumericDatabase() {
        RedisProperties properties =
                bind(Map.of("spring.redis.url", "redis://redis.internal:6380/main"));

        assertThatThrownBy(properties::resolve)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("/main");
    }

    @Test
    void rejectsUrlCombinedWithSentinel() {
        RedisProperties properties = bind(Map.of(
                "spring.redis.url", "redis://redis.internal:6380/0",
                "spring.redis.sentinel.master", "mymaster",
                "spring.redis.sentinel.nodes", "10.0.0.1:26379"));

        assertThatThrownBy(properties::resolve)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("spring.redis.url")
                .hasMessageContaining("spring.redis.sentinel.master");
    }

    @Test
    void rejectsSentinelMasterWithoutNodes() {
        RedisProperties properties =
                bind(Map.of("spring.redis.sentinel.master", "mymaster"));

        assertThatThrownBy(properties::resolve)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("spring.redis.sentinel.nodes");
    }

    @Test
    void rejectsSentinelNodeWithoutPort() {
        RedisProperties properties = bind(Map.of(
                "spring.redis.sentinel.master", "mymaster",
                "spring.redis.sentinel.nodes", "10.0.0.1"));

        assertThatThrownBy(properties::resolve)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("10.0.0.1");
    }

    @Test
    void rejectsClusterModeAsUnsupported() {
        RedisProperties properties = bind(
                Map.of("spring.redis.cluster.nodes", "10.0.0.1:6379,10.0.0.2:6379"));

        assertThatThrownBy(properties::resolve)
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("cluster mode is not supported")
                .hasMessageContaining("spring.redis.cluster.nodes");
    }

    @Test
    void keepsSentinelNodesWithSurroundingBlanksTrimmed() {
        RedisProperties.Sentinel sentinel =
                new RedisProperties.Sentinel("mymaster", List.of(" 10.0.0.1:26379 ", ""));

        assertThat(sentinel.nodes()).containsExactly("10.0.0.1:26379");
    }
}
