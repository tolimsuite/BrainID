package cn.tolim.brainid.sso.impersonation;

import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicket;
import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicketStore;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

@Repository
public class RedisImpersonationTicketStore implements ImpersonationTicketStore {

    static final String KEY_PREFIX = "brainid:impersonation:ticket:";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final RedisConnectionFactory connectionFactory;

    public RedisImpersonationTicketStore(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public void save(ImpersonationTicket ticket, int ttlSeconds) {
        RedisConnection connection = connectionFactory.getConnection();
        try {
            connection.setex(KEY_PREFIX + ticket.ticketId(), ttlSeconds, write(ticket));
        } finally {
            connection.close();
        }
    }

    @Override
    public ImpersonationTicket consume(String ticketId) {
        RedisConnection connection = connectionFactory.getConnection();
        try {
            // A single GETDEL makes the one-time use atomic across nodes.
            String value = connection.getConn().getDel(KEY_PREFIX + ticketId);
            return value == null ? null : read(value);
        } finally {
            connection.close();
        }
    }

    private static String write(ImpersonationTicket ticket) {
        try {
            return MAPPER.writeValueAsString(ticket);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Impersonation ticket cannot be written as JSON", exception);
        }
    }

    private static ImpersonationTicket read(String value) {
        try {
            return MAPPER.readValue(value, ImpersonationTicket.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Impersonation ticket cannot be read as JSON", exception);
        }
    }
}