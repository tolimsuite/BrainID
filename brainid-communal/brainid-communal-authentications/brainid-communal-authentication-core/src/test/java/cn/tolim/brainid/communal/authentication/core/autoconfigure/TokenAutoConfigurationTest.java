package cn.tolim.brainid.communal.authentication.core.autoconfigure;

import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.junit.jupiter.api.Test;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisConnectionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TokenAutoConfigurationTest {

    @Test
    void jdbcPersistenceIsRejectedAtStartup() {
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);

        assertThatThrownBy(() -> TokenAutoConfiguration.validatePersistence(
                ConstsPersistence.JDBC, factory))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JDBC")
                .hasMessageContaining("Redis");
    }

    @Test
    void unreachableRedisFailsFastWithConfigurationHint() {
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
        when(factory.getHostName()).thenReturn("redis.internal");
        when(factory.getPort()).thenReturn(6379);
        when(factory.open()).thenThrow(new JedisConnectionException("Connection refused"));

        assertThatThrownBy(() -> TokenAutoConfiguration.validatePersistence(
                ConstsPersistence.REDIS, factory))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("redis.internal:6379")
                .hasMessageContaining("REDIS_HOST");
    }

    @Test
    void reachableRedisPassesStartupCheck() {
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
        Jedis jedis = mock(Jedis.class);
        when(factory.open()).thenReturn(jedis);

        assertThatCode(() -> TokenAutoConfiguration.validatePersistence(
                ConstsPersistence.REDIS, factory))
                .doesNotThrowAnyException();
        verify(jedis).ping();
    }

    @Test
    void inMemoryPersistenceIsAllowed() {
        assertThatCode(() -> TokenAutoConfiguration.validatePersistence(
                ConstsPersistence.INMEMORY, mock(RedisConnectionFactory.class)))
                .doesNotThrowAnyException();
    }
}
