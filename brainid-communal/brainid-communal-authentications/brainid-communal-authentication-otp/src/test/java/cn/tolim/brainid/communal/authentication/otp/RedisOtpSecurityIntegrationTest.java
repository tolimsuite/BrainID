package cn.tolim.brainid.communal.authentication.otp;

import cn.tolim.brainid.communal.authentication.otp.ratelimit.RedisOtpRateLimiter;
import cn.tolim.brainid.communal.authentication.otp.token.RedisOtpTokenStore;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import redis.clients.jedis.JedisPoolConfig;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("database")
@Testcontainers(disabledWithoutDocker = true)
class RedisOtpSecurityIntegrationTest {

    private static final String TYPE = AbstractOtpAuthn.OtpTypes.SMS;

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
                    .withExposedPorts(6379);

    static RedisConnectionFactory connectionFactory;
    static RedisOtpTokenStore tokenStore;
    static RedisOtpRateLimiter rateLimiter;

    @BeforeAll
    static void setUp() {
        connectionFactory = new RedisConnectionFactory();
        connectionFactory.setHostName(REDIS.getHost());
        connectionFactory.setPort(REDIS.getMappedPort(6379));
        connectionFactory.setTimeOut(3000);
        connectionFactory.setPoolConfig(new JedisPoolConfig());
        tokenStore = new RedisOtpTokenStore(connectionFactory);
        rateLimiter = new RedisOtpRateLimiter(connectionFactory);
    }

    @Test
    void consumesCodeAtomicallyThroughLua() {
        UserInfo user = user("redis-it-consume");
        tokenStore.store(user, "123456", "13800000000", TYPE);

        assertThat(tokenStore.validate(user, "123456", TYPE, 300)).isTrue();
        assertThat(tokenStore.validate(user, "123456", TYPE, 300)).isFalse();
    }

    @Test
    void fiveFailedAttemptsLockTheCode() {
        UserInfo user = user("redis-it-lockout");
        tokenStore.store(user, "123456", "13800000000", TYPE);
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(tokenStore.validate(user, "000000", TYPE, 300)).isFalse();
        }

        assertThat(tokenStore.validate(user, "123456", TYPE, 300)).isFalse();
    }

    @Test
    void successfulValidationResetsFailureCounter() {
        UserInfo user = user("redis-it-success-resets");
        tokenStore.store(user, "123456", "13800000000", TYPE);
        for (int attempt = 0; attempt < 4; attempt++) {
            assertThat(tokenStore.validate(user, "000000", TYPE, 300)).isFalse();
        }

        assertThat(tokenStore.validate(user, "123456", TYPE, 300)).isTrue();
        tokenStore.store(user, "654321", "13800000000", TYPE);
        for (int attempt = 0; attempt < 4; attempt++) {
            assertThat(tokenStore.validate(user, "000000", TYPE, 300)).isFalse();
        }
        assertThat(tokenStore.validate(user, "654321", TYPE, 300)).isTrue();
    }

    @Test
    void reissuedCodeResetsFailureCounter() {
        UserInfo user = user("redis-it-resend-resets");
        tokenStore.store(user, "111111", "13800000000", TYPE);
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(tokenStore.validate(user, "000000", TYPE, 300)).isFalse();
        }

        tokenStore.store(user, "222222", "13800000000", TYPE);

        assertThat(tokenStore.validate(user, "222222", TYPE, 300)).isTrue();
    }

    @Test
    void rateLimiterAllowsFiveThenBlocksAndResetClears() {
        String scope = "redis-it-rate";
        String key = "alice";
        try {
            for (int attempt = 0; attempt < 5; attempt++) {
                assertThat(rateLimiter.tryAcquire(scope, key, 5, 300)).isTrue();
            }
            assertThat(rateLimiter.tryAcquire(scope, key, 5, 300)).isFalse();

            rateLimiter.reset(scope, key);

            assertThat(rateLimiter.tryAcquire(scope, key, 5, 300)).isTrue();
        } finally {
            rateLimiter.reset(scope, key);
        }
    }

    private static UserInfo user(String username) {
        UserInfo user = new UserInfo();
        user.setUsername(username);
        return user;
    }
}
