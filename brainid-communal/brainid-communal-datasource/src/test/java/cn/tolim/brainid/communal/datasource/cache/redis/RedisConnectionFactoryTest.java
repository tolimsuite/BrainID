package cn.tolim.brainid.communal.datasource.cache.redis;

import org.junit.jupiter.api.Test;
import redis.clients.jedis.JedisPoolConfig;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedisConnectionFactoryTest {

    @Test
    void initializesStandalonePoolWithoutConnecting() {
        RedisConnectionFactory factory = new RedisConnectionFactory();
        factory.setHostName("127.0.0.1");
        factory.setPort(1);
        factory.setTimeOut(200);
        factory.setPoolConfig(new JedisPoolConfig());

        assertThatCode(factory::initPool).doesNotThrowAnyException();

        assertThat(factory.getMode()).isEqualTo(RedisConnectionFactory.Mode.STANDALONE);
        assertThat(factory.describeEndpoint()).isEqualTo("127.0.0.1:1/0");
    }

    @Test
    void appliesLocalhostDefaultsWhenNothingIsConfigured() {
        RedisConnectionFactory factory = new RedisConnectionFactory();
        factory.setPoolConfig(new JedisPoolConfig());

        factory.initPool();

        assertThat(factory.getHostName()).isEqualTo("localhost");
        assertThat(factory.getPort()).isEqualTo(6379);
        assertThat(factory.getTimeOut()).isEqualTo(RedisDefaultConfig.DEFAULT_TIMEOUT);
        assertThat(factory.describeEndpoint()).isEqualTo("localhost:6379/0");
    }

    @Test
    void selectsSentinelModeWhenMasterAndNodesAreConfigured() {
        RedisConnectionFactory factory = new RedisConnectionFactory();
        factory.setSentinelMaster("mymaster");
        factory.setSentinelNodes(List.of("10.0.0.1:26379", "10.0.0.2:26379"));
        factory.setPassword("top-secret");

        assertThat(factory.getMode()).isEqualTo(RedisConnectionFactory.Mode.SENTINEL);
        assertThat(factory.describeEndpoint())
                .contains("mymaster", "10.0.0.1:26379", "10.0.0.2:26379")
                .doesNotContain("top-secret");
    }

    @Test
    void keepsDatabaseInEndpointDescription() {
        RedisConnectionFactory factory = new RedisConnectionFactory();
        factory.setDatabase(3);

        assertThat(factory.describeEndpoint()).isEqualTo("localhost:6379/3");
    }

    @Test
    void rejectsSentinelMasterWithoutNodes() {
        RedisConnectionFactory factory = new RedisConnectionFactory();
        factory.setSentinelMaster("mymaster");

        assertThatThrownBy(factory::initPool)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("mymaster")
                .hasMessageContaining("nodes");
    }

    @Test
    void rejectsSentinelNodesWithoutMaster() {
        RedisConnectionFactory factory = new RedisConnectionFactory();
        factory.setSentinelNodes(List.of("10.0.0.1:26379"));

        assertThatThrownBy(factory::initPool)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("master")
                .hasMessageContaining("10.0.0.1:26379");
    }

    @Test
    void reportsUnreachableSentinelsWithoutLeakingPassword() {
        RedisConnectionFactory factory = new RedisConnectionFactory();
        factory.setSentinelMaster("mymaster");
        factory.setSentinelNodes(List.of("127.0.0.1:1"));
        factory.setPassword("top-secret");
        factory.setTimeOut(200);
        factory.setPoolConfig(new JedisPoolConfig());

        assertThatThrownBy(factory::initPool)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("sentinel mymaster")
                .hasMessageNotContaining("top-secret");
    }
}
