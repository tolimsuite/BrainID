package cn.tolim.brainid.communal.datasource.autoconfigure;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisHealth;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisHealthProbe;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(after = RedisHealthAutoConfiguration.class)
@ConditionalOnClass(HealthIndicator.class)
@ConditionalOnBean(RedisHealthProbe.class)
public class RedisHealthIndicatorAutoConfiguration {

    @Bean
    HealthIndicator redisHealthIndicator(RedisHealthProbe probe) {
        return () -> {
            RedisHealth health = probe.check();
            Health.Builder builder = health.status() == RedisHealth.Status.UP
                    ? Health.up() : Health.down();
            builder.withDetail("endpoint", health.endpoint())
                    .withDetail("latencyMillis", health.latencyMillis());
            if (health.error() != null) {
                builder.withDetail("error", health.error());
            }
            return builder.build();
        };
    }
}