package cn.tolim.brainid.communal.datasource.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import static org.assertj.core.api.Assertions.assertThat;

class RedisHealthAutoConfigurationTest {

    @Test
    void healthProbeIsGatedByHealthEnabledProperty() {
        ConditionalOnProperty condition =
                RedisHealthAutoConfiguration.class.getAnnotation(ConditionalOnProperty.class);

        assertThat(condition).isNotNull();
        assertThat(condition.prefix()).isEqualTo("brainid.redis");
        assertThat(condition.name()).containsExactly("health-enabled");
        assertThat(condition.havingValue()).isEqualTo("true");
    }
}
