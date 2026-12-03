package cn.tolim.brainid.communal.protocol.cas.ticket;

import cn.tolim.brainid.communal.protocol.cas.ticket.generator.DefaultUniqueTicketIdGenerator;

public abstract class RandomServiceTicketServices implements TicketServices {

    private DefaultUniqueTicketIdGenerator generator = new DefaultUniqueTicketIdGenerator();

    @Override
    public String createTicket(Ticket ticket) {
        String ticketId = "";
        if ("ServiceTicketImpl".equalsIgnoreCase(ticket.getClass().getSimpleName())) {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.SERVICE_TICKET_PREFIX);
        } else if ("ProxyTicketImpl".equalsIgnoreCase(ticket.getClass().getSimpleName())) {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.PROXY_TICKET_PREFIX);
        } else if ("TicketGrantingTicketImpl".equalsIgnoreCase(ticket.getClass().getSimpleName())) {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.TICKET_GRANTING_TICKET_PREFIX);
        } else if ("ProxyGrantingTicketImpl".equalsIgnoreCase(ticket.getClass().getSimpleName())) {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.PROXY_GRANTING_TICKET_PREFIX);
        } else if ("ProxyGrantingTicketIOUImpl".equalsIgnoreCase(ticket.getClass().getSimpleName())) {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.PROXY_GRANTING_TICKET_IOU_PREFIX);
            return ticketId;
        } else {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.SERVICE_TICKET_PREFIX);
        }

        store(ticketId, ticket);
        return ticketId;
    }

    @Override
    public String createTicket(Ticket ticket, int validitySeconds) {

        String ticketId = "";
        if ("ServiceTicketImpl".equalsIgnoreCase(ticket.getClass().getSimpleName())) {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.SERVICE_TICKET_PREFIX);
        } else if ("ProxyTicketImpl".equalsIgnoreCase(ticket.getClass().getSimpleName())) {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.PROXY_TICKET_PREFIX);
        } else if ("TicketGrantingTicketImpl".equalsIgnoreCase(ticket.getClass().getSimpleName())) {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.TICKET_GRANTING_TICKET_PREFIX);
        } else if ("ProxyGrantingTicketImpl".equalsIgnoreCase(ticket.getClass().getSimpleName())) {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.PROXY_GRANTING_TICKET_PREFIX);
        } else if ("ProxyGrantingTicketIOUImpl".equalsIgnoreCase(ticket.getClass().getSimpleName())) {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.PROXY_GRANTING_TICKET_IOU_PREFIX);
            return ticketId;
        } else {
            ticketId = generator.getNewTicketId(CasConstants.PREFIX.SERVICE_TICKET_PREFIX);
        }

        store(ticketId, ticket, validitySeconds);
        return ticketId;
    }

    @Override
    public Ticket consumeTicket(String ticketId) throws Exception {
        Ticket ticket = this.remove(ticketId);
        if (ticket == null) {
            throw new Exception("Invalid authorization code: " + ticketId);
        }
        return ticket;
    }

}
