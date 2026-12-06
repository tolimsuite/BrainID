package cn.tolim.brainid.communal.datasource.cache.redis;

import org.junit.jupiter.api.Test;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisConnectionException;

import static org.assertj.core.api.Assertions.assertThat;

class RedisHealthProbeTest {

    @Test
    void reportsUpWhenPingSucceeds() {
        RedisConnectionFactory factory = new RedisConnectionFactory() {
            @Override
            public Jedis open() {
                return new Jedis() {
                    @Override
                    public String ping() {
                        return "PONG";
                    }

                    @Override
                    public void close() {
                    }
                };
            }
        };
        factory.setPassword("top-secret");

        RedisHealth health = new RedisHealthProbe(factory).check();

        assertThat(health.status()).isEqualTo(RedisHealth.Status.UP);
        assertThat(health.endpoint()).isEqualTo("localhost:6379/0");
        assertThat(health.error()).isNull();
        assertThat(health.latencyMillis()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void reportsDownWhenConnectionFails() {
        RedisConnectionFactory factory = new RedisConnectionFactory() {
            @Override
            public Jedis open() {
                throw new JedisConnectionException("Connection refused to localhost:6379");
            }
        };
        factory.setPassword("top-secret");

        RedisHealth health = new RedisHealthProbe(factory).check();

        assertThat(health.status()).isEqualTo(RedisHealth.Status.DOWN);
        assertThat(health.error()).contains("Connection refused");
        assertThat(health.endpoint()).doesNotContain("top-secret");
    }

    @Test
    void reportsDownWhenPoolInitializationFails() {
        RedisConnectionFactory factory = new RedisConnectionFactory() {
            @Override
            public Jedis open() {
                throw new IllegalStateException(
                        "Failed to initialize Redis pool for sentinel mymaster [10.0.0.1:26379]");
            }
        };

        RedisHealth health = new RedisHealthProbe(factory).check();

        assertThat(health.status()).isEqualTo(RedisHealth.Status.DOWN);
        assertThat(health.error()).contains("sentinel mymaster");
    }

    @Test
    void reportsDownWhenPingFails() {
        RedisConnectionFactory factory = new RedisConnectionFactory() {
            @Override
            public Jedis open() {
                return new Jedis() {
                    @Override
                    public String ping() {
                        throw new JedisConnectionException("read timed out");
                    }

                    @Override
                    public void close() {
                    }
                };
            }
        };

        RedisHealth health = new RedisHealthProbe(factory).check();

        assertThat(health.status()).isEqualTo(RedisHealth.Status.DOWN);
        assertThat(health.error()).isEqualTo("read timed out");
    }
}
