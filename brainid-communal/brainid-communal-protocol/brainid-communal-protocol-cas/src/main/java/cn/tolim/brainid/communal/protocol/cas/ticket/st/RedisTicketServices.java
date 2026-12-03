package cn.tolim.brainid.communal.protocol.cas.ticket.st;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import cn.tolim.brainid.communal.protocol.cas.ticket.RandomServiceTicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.Ticket;

public class RedisTicketServices extends RandomServiceTicketServices {

    public static String PREFIX = "brainid:cas:ticket:st:";
    protected int serviceTicketValiditySeconds = 60 * 10;
    RedisConnectionFactory connectionFactory;

    public RedisTicketServices(RedisConnectionFactory connectionFactory) {
        super();
        this.connectionFactory = connectionFactory;
    }

    public RedisTicketServices() {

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
        conn.setexObject(prefixTicketId(ticketId), validitySeconds, ticket);
        conn.close();

    }

    @Override
    public Ticket remove(String ticketId) {
        RedisConnection conn = connectionFactory.getConnection();
        Ticket ticket = conn.getObject(prefixTicketId(ticketId));
        conn.delete(prefixTicketId(ticketId));
        conn.close();
        return ticket;
    }

    @Override
    public Ticket get(String ticketId) {
        RedisConnection conn = connectionFactory.getConnection();
        Ticket ticket = conn.getObject(prefixTicketId(ticketId));
        conn.close();
        return ticket;
    }

    public String prefixTicketId(String ticketId) {
        return PREFIX + ticketId;
    }

}
