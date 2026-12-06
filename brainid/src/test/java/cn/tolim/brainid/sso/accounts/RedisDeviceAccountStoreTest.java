package cn.tolim.brainid.sso.accounts;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import redis.clients.jedis.Jedis;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisDeviceAccountStoreTest {

    private final Map<String, Map<String, String>> hashes = new HashMap<>();
    private RedisDeviceAccountStore store;

    @BeforeEach
    void setUp() {
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        Jedis jedis = mock(Jedis.class);
        when(connectionFactory.open()).thenReturn(jedis);
        when(jedis.hgetAll(anyString())).thenAnswer(invocation ->
                hashes.getOrDefault(invocation.getArgument(0), Map.of()));
        when(jedis.hget(anyString(), anyString())).thenAnswer(invocation -> {
            Map<String, String> hash = hashes.get(invocation.getArgument(0));
            return hash == null ? null : hash.get(invocation.getArgument(1));
        });
        when(jedis.hset(anyString(), anyString(), anyString())).thenAnswer(invocation -> {
            hashes.computeIfAbsent(invocation.getArgument(0), key -> new HashMap<>())
                    .put(invocation.getArgument(1), invocation.getArgument(2));
            return 1L;
        });
        doAnswer(invocation -> {
            Map<String, String> hash = hashes.get(invocation.getArgument(0));
            if (hash != null) {
                hash.remove(invocation.getArgument(1));
            }
            return 1L;
        }).when(jedis).hdel(anyString(), anyString());
        store = new RedisDeviceAccountStore(connectionFactory);
    }

    @Test
    void accountsAreStoredUnderTheDeviceScopedKey() {
        store.save("device-a", account("session-1", "user-1", "alice"));

        assertThat(hashes).containsOnlyKeys("brainid:accounts:device-a");
        assertThat(store.find("device-a", "session-1"))
                .hasValueSatisfying(account -> {
                    assertThat(account.userId()).isEqualTo("user-1");
                    assertThat(account.username()).isEqualTo("alice");
                });
    }

    @Test
    void accountsOfOneDeviceAreInvisibleToAnotherDevice() {
        store.save("device-a", account("session-1", "user-1", "alice"));

        assertThat(store.accounts("device-b")).isEmpty();
        assertThat(store.find("device-b", "session-1")).isEmpty();
    }

    @Test
    void removingAnAccountKeepsTheOtherAccountsOfTheDevice() {
        store.save("device-a", account("session-1", "user-1", "alice"));
        store.save("device-a", account("session-2", "user-2", "bob"));

        store.remove("device-a", "session-1");

        assertThat(store.accounts("device-a"))
                .extracting(DeviceAccount::sessionId)
                .containsExactly("session-2");
    }

    @Test
    void theDeviceKeyExpiresSoStaleBrowsersDoNotAccumulate() {
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        Jedis jedis = mock(Jedis.class);
        when(connectionFactory.open()).thenReturn(jedis);
        RedisDeviceAccountStore expiringStore = new RedisDeviceAccountStore(connectionFactory);

        expiringStore.save("device-a", account("session-1", "user-1", "alice"));

        verify(jedis).expire(eq("brainid:accounts:device-a"), anyLong());
    }

    private DeviceAccount account(String sessionId, String userId, String username) {
        return new DeviceAccount(sessionId, userId, username, username, "inst-1", 1L);
    }
}