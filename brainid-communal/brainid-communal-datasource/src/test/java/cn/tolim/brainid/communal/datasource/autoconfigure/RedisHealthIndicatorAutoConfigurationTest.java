package cn.tolim.brainid.communal.datasource.autoconfigure;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisHealth;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisHealthProbe;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;

import static org.assertj.core.api.Assertions.assertThat;

class RedisHealthIndicatorAutoConfigurationTest {

    private final RedisHealthIndicatorAutoConfiguration configuration =
            new RedisHealthIndicatorAutoConfiguration();

    @Test
    void reportsUpWithEndpointAndLatency() {
        Health health = configuration.redisHealthIndicator(
                probe(RedisHealth.Status.UP, "redis://localhost:6379/0", 3, null)).health();

        assertThat(health.getStatus().getCode()).isEqualTo("UP");
        assertThat(health.getDetails())
                .containsEntry("endpoint", "redis://localhost:6379/0")
                .containsEntry("latencyMillis", 3L)
                .doesNotContainKey("error");
    }

    @Test
    void reportsDownWithTheFailureReason() {
        Health health = configuration.redisHealthIndicator(
                probe(RedisHealth.Status.DOWN, "redis://localhost:6379/0", 5,
                        "connection refused")).health();

        assertThat(health.getStatus().getCode()).isEqualTo("DOWN");
        assertThat(health.getDetails()).containsEntry("error", "connection refused");
    }

    private static RedisHealthProbe probe(RedisHealth.Status status, String endpoint,
                                          long latencyMillis, String error) {
        return new RedisHealthProbe(null) {
            @Override
            public RedisHealth check() {
                return new RedisHealth(status, endpoint, latencyMillis, error);
            }
        };
    }
}