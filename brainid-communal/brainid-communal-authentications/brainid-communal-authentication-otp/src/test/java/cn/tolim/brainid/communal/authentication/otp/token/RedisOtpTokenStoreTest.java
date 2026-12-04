package cn.tolim.brainid.communal.authentication.otp.token;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import redis.clients.jedis.Jedis;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RedisOtpTokenStoreTest {

    private final Map<String, String> values = new HashMap<>();
    private final Map<String, Long> counters = new HashMap<>();
    private RedisOtpTokenStore store;

    @BeforeEach
    void setUp() {
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        Jedis jedis = mock(Jedis.class);
        when(connectionFactory.open()).thenReturn(jedis);
        when(jedis.get(anyString()))
                .thenAnswer(invocation -> values.get(invocation.getArgument(0)));
        doAnswer(invocation -> {
            values.put(invocation.getArgument(0), invocation.getArgument(2));
            return "OK";
        }).when(jedis).setex(anyString(), anyLong(), anyString());
        doAnswer(invocation -> {
            values.remove(invocation.getArgument(0));
            counters.remove(invocation.getArgument(0));
            return 1L;
        }).when(jedis).del(anyString());
        when(jedis.incr(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            long next = counters.merge(key, 1L, Long::sum);
            return next;
        });
        when(jedis.eval(anyString(), anyList(), anyList()))
                .thenAnswer(invocation -> {
                    List<String> keys = invocation.getArgument(1);
                    List<String> args = invocation.getArgument(2);
                    String stored = values.get(keys.get(0));
                    if (stored != null && stored.equals(args.get(0))) {
                        values.remove(keys.get(0));
                        return 1L;
                    }
                    return 0L;
                });
        store = new RedisOtpTokenStore(connectionFactory);
    }

    @Test
    void codeIsConsumedAfterSuccessfulValidation() {
        UserInfo user = user("redis-consume-once");
        store.store(user, "123456", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);

        assertThat(store.validate(user, "123456", AbstractOtpAuthn.OtpTypes.SMS, 300)).isTrue();
        assertThat(store.validate(user, "123456", AbstractOtpAuthn.OtpTypes.SMS, 300)).isFalse();
    }

    @Test
    void fiveFailedAttemptsLockTheCode() {
        UserInfo user = user("redis-lockout");
        store.store(user, "123456", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(store.validate(user, "000000", AbstractOtpAuthn.OtpTypes.SMS, 300))
                    .isFalse();
        }

        assertThat(store.validate(user, "123456", AbstractOtpAuthn.OtpTypes.SMS, 300)).isFalse();
    }

    @Test
    void reissuedCodeResetsFailedAttempts() {
        UserInfo user = user("redis-resend-resets");
        store.store(user, "111111", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(store.validate(user, "000000", AbstractOtpAuthn.OtpTypes.SMS, 300))
                    .isFalse();
        }

        store.store(user, "222222", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);

        assertThat(store.validate(user, "222222", AbstractOtpAuthn.OtpTypes.SMS, 300)).isTrue();
    }

    @Test
    void invalidateAllClearsCodesAndAttemptCounters() {
        UserInfo user = user("redis-invalidate-all");
        store.store(user, "123456", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);
        store.validate(user, "000000", AbstractOtpAuthn.OtpTypes.SMS, 300);

        store.invalidateAll(user);

        assertThat(store.validate(user, "123456", AbstractOtpAuthn.OtpTypes.SMS, 300)).isFalse();
    }

    @Test
    void blankTokenNeverConsumesTheCode() {
        UserInfo user = user("redis-blank-token");
        store.store(user, "123456", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);

        assertThat(store.validate(user, " ", AbstractOtpAuthn.OtpTypes.SMS, 300)).isFalse();
        assertThat(store.validate(user, "123456", AbstractOtpAuthn.OtpTypes.SMS, 300)).isTrue();
    }

    private static UserInfo user(String username) {
        UserInfo user = new UserInfo();
        user.setUsername(username);
        return user;
    }
}
