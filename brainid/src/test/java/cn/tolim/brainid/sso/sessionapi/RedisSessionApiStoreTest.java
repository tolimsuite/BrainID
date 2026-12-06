package cn.tolim.brainid.sso.sessionapi;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.junit.jupiter.api.Test;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.params.SetParams;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisSessionApiStoreTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final String KEY = RedisSessionApiStore.KEY_PREFIX + "session-1";
    private static final String CLAIM_KEY =
            KEY + RedisSessionApiStore.COMPLETION_CLAIM_SUFFIX;

    private final RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
    private final RedisConnection connection = mock(RedisConnection.class);
    private final Jedis jedis = mock(Jedis.class);
    private final RedisSessionApiStore store = new RedisSessionApiStore(connectionFactory,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void savesTheIntentWithTheRemainingLifetime() {
        when(connectionFactory.getConnection()).thenReturn(connection);
        SessionIntent intent = new SessionIntent("session-1", "hash-1", NOW.plusSeconds(120));

        store.save(intent);

        verify(connection).setexObject(KEY, 120, intent);
        verify(connection).close();
    }

    @Test
    void skipsSavingAnIntentThatIsAlreadyExpired() {
        SessionIntent intent = new SessionIntent("session-1", "hash-1", NOW.minusSeconds(1));

        store.save(intent);

        verify(connectionFactory, never()).getConnection();
    }

    @Test
    void returnsAStoredIntent() {
        when(connectionFactory.getConnection()).thenReturn(connection);
        SessionIntent intent = new SessionIntent("session-1", "hash-1", NOW.plusSeconds(60));
        when(connection.getObject(KEY)).thenReturn(intent);

        assertThat(store.find("session-1")).containsSame(intent);
        verify(connection).close();
    }

    @Test
    void discardsAStoredIntentThatHasExpired() {
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.getObject(KEY))
                .thenReturn(new SessionIntent("session-1", "hash-1", NOW));

        assertThat(store.find("session-1")).isEmpty();
        verify(connection).delete(KEY);
    }

    @Test
    void deleteRemovesTheStoredKey() {
        when(connectionFactory.getConnection()).thenReturn(connection);

        store.delete("session-1");

        verify(connection).delete(KEY);
        verify(connection).close();
    }

    @Test
    void claimsCompletionWithAnExpiringMarker() {
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.getConn()).thenReturn(jedis);
        when(jedis.set(eq(CLAIM_KEY), eq("1"), any(SetParams.class))).thenReturn("OK");

        assertThat(store.tryClaimCompletion("session-1")).isTrue();
        verify(connection).close();
    }

    @Test
    void rejectsACompletionClaimHeldByAnotherRequest() {
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.getConn()).thenReturn(jedis);
        when(jedis.set(eq(CLAIM_KEY), eq("1"), any(SetParams.class))).thenReturn(null);

        assertThat(store.tryClaimCompletion("session-1")).isFalse();
        verify(connection).close();
    }

    @Test
    void releaseRemovesTheCompletionClaim() {
        when(connectionFactory.getConnection()).thenReturn(connection);

        store.releaseCompletionClaim("session-1");

        verify(connection).delete(CLAIM_KEY);
        verify(connection).close();
    }
}