package cn.tolim.brainid.communal.protocol.cas.ticket.pgt;

import cn.tolim.brainid.communal.protocol.cas.ticket.RandomServiceTicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.Ticket;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.util.concurrent.TimeUnit;

public class InMemoryProxyGrantingTicketServices extends RandomServiceTicketServices {

    protected static final Cache<String, Ticket> casTicketStore =
            Caffeine.newBuilder()
                    .expireAfterWrite(60, TimeUnit.MINUTES)
                    .build();

    @Override
    public void store(String ticketId, Ticket ticket) {
        store(ticketId, ticket, 60 * 3);
    }

    @Override
    public void store(String ticketId, Ticket ticket, int validitySeconds) {
        casTicketStore.put(ticketId, ticket);
    }

    @Override
    public Ticket remove(String ticketId) {
        Ticket ticket = casTicketStore.getIfPresent(ticketId);
        casTicketStore.invalidate(ticketId);
        return ticket;
    }

    @Override
    public Ticket get(String ticket) {
        return casTicketStore.getIfPresent(ticket);
    }

}
