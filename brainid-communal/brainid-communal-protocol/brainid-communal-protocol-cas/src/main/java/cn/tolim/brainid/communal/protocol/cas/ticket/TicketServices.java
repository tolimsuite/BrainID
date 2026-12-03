package cn.tolim.brainid.communal.protocol.cas.ticket;

public interface TicketServices {

    String createTicket(Ticket ticket);

    String createTicket(Ticket ticket, int validitySeconds);

    Ticket consumeTicket(String ticketId)
            throws Exception;

    public void store(String ticketId, Ticket ticket);

    public void store(String ticketId, Ticket ticket, int validitySeconds);

    public Ticket remove(String ticket);

    public Ticket get(String ticketId);

}
