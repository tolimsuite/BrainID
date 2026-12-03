package cn.tolim.brainid.communal.protocol.cas.ticket.tgt;

import cn.tolim.brainid.communal.protocol.cas.ticket.RandomServiceTicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.Ticket;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.util.concurrent.TimeUnit;

public class InMemoryTicketGrantingTicketServices extends RandomServiceTicketServices {

    protected static final Cache<String, Ticket> casTicketGrantingTicketStore =
            Caffeine.newBuilder()
                    .expireAfterWrite(2, TimeUnit.DAYS)
                    .build();

    @Override
    public void store(String ticketId, Ticket ticket) {
        store(ticketId, ticket, 60 * 3);
    }

    @Override
    public void store(String ticketId, Ticket ticket, int validitySeconds) {
        casTicketGrantingTicketStore.put(ticketId, ticket);

    }

    @Override
    public Ticket remove(String ticketId) {
        Ticket ticket = casTicketGrantingTicketStore.getIfPresent(ticketId);
        casTicketGrantingTicketStore.invalidate(ticketId);
        return ticket;
    }

    @Override
    public Ticket get(String ticketId) {
        Ticket ticket = casTicketGrantingTicketStore.getIfPresent(ticketId);
        return ticket;
    }

}
