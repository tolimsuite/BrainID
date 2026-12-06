package cn.tolim.brainid.communal.data.idm.impersonation;

public interface ImpersonationTicketStore {

    void save(ImpersonationTicket ticket, int ttlSeconds);

    ImpersonationTicket consume(String ticketId);
}