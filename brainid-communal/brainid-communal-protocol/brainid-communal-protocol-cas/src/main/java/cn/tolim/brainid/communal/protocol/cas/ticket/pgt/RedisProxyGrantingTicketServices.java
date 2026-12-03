package cn.tolim.brainid.communal.protocol.cas.ticket.pgt;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import cn.tolim.brainid.communal.protocol.cas.ticket.RandomServiceTicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.Ticket;

public class RedisProxyGrantingTicketServices extends RandomServiceTicketServices {

    public static String PREFIX = "brainid:cas:ticket:pgt:";
    protected int serviceTicketValiditySeconds = 60 * 60;
    RedisConnectionFactory connectionFactory;

    public RedisProxyGrantingTicketServices(RedisConnectionFactory connectionFactory) {
        super();
        this.connectionFactory = connectionFactory;
    }

    public RedisProxyGrantingTicketServices() {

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
