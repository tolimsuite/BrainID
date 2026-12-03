package cn.tolim.brainid.communal.protocol.cas.ticket.tgt;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import cn.tolim.brainid.communal.protocol.cas.ticket.RandomServiceTicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.Ticket;

public class RedisTicketGrantingTicketServices extends RandomServiceTicketServices {

    public static String PREFIX = "brainid:cas:ticket:tgt:";
    protected int serviceTicketValiditySeconds = 60 * 60 * 24 * 2;
    RedisConnectionFactory connectionFactory;

    public RedisTicketGrantingTicketServices(RedisConnectionFactory connectionFactory) {
        super();
        this.connectionFactory = connectionFactory;
    }

    public RedisTicketGrantingTicketServices() {

    }

    public void setConnectionFactory(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public void store(String ticketId, Ticket ticket) {
        store(ticketId, ticket, serviceTicketValiditySeconds);
    }

    @Override
    public void store(String ticketId, Ticket ticket, int validitySeconds) {
        RedisConnection conn = connectionFactory.getConnection();
        conn.setexObject(PREFIX + ticketId, validitySeconds, ticket);
        conn.close();
    }

    @Override
    public Ticket remove(String ticketId) {
        RedisConnection conn = connectionFactory.getConnection();
        Ticket ticket = conn.getObject(PREFIX + ticketId);
        conn.delete(PREFIX + ticketId);
        conn.close();
        return ticket;
    }

    @Override
    public Ticket get(String ticketId) {
        RedisConnection conn = connectionFactory.getConnection();
        Ticket ticket = conn.getObject(PREFIX + ticketId);
        conn.close();
        return ticket;
    }

}
