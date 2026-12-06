package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicket;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import redis.clients.jedis.Jedis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisImpersonationTicketStoreTest {

    private static final String KEY = "brainid:impersonation:ticket:ticket-1";

    private RedisConnection connection;
    private Jedis jedis;
    private RedisImpersonationTicketStore store;

    @BeforeEach
    void setUp() {
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
        connection = mock(RedisConnection.class);
        jedis = mock(Jedis.class);
        when(factory.getConnection()).thenReturn(connection);
        when(connection.getConn()).thenReturn(jedis);
        store = new RedisImpersonationTicketStore(factory);
    }

    @Test
    void saveStoresJsonWithShortTtl() throws Exception {
        store.save(ticket(), 30);

        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        verify(connection).setex(eq(KEY), eq(30L), value.capture());
        verify(connection).close();
        ImpersonationTicket stored = new ObjectMapper()
                .readValue(value.getValue(), ImpersonationTicket.class);
        assertThat(stored.actorId()).isEqualTo("admin-1");
        assertThat(stored.targetId()).isEqualTo("user-1");
        assertThat(stored.reason()).isEqualTo("support case 42");
    }

    @Test
    void consumeDeletesTheKeyAtomically() {
        when(jedis.getDel(KEY)).thenReturn(json(), null);

        assertThat(store.consume("ticket-1")).isNotNull();
        assertThat(store.consume("ticket-1")).isNull();
        verify(connection, times(2)).close();
    }

    @Test
    void consumeRejectsMalformedTicketJson() {
        when(jedis.getDel(KEY)).thenReturn("{not-json");

        assertThatThrownBy(() -> store.consume("ticket-1"))
                .isInstanceOf(IllegalStateException.class);
        verify(connection).close();
    }

    private static ImpersonationTicket ticket() {
        return new ImpersonationTicket("ticket-1", "admin-1", "admin", "user-1", "inst-1",
                "support case 42", 0L, 30_000L);
    }

    private static String json() {
        return "{\"ticketId\":\"ticket-1\",\"actorId\":\"admin-1\",\"actorName\":\"admin\","
                + "\"targetId\":\"user-1\",\"instId\":\"inst-1\","
                + "\"reason\":\"support case 42\",\"issuedAt\":0,\"expiresAt\":30000}";
    }
}