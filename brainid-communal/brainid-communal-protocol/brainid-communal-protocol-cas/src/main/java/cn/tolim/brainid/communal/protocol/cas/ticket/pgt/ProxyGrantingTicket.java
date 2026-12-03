package cn.tolim.brainid.communal.protocol.cas.ticket.pgt;

import cn.tolim.brainid.communal.protocol.cas.ticket.ExpirationPolicy;
import cn.tolim.brainid.communal.protocol.cas.ticket.Service;
import cn.tolim.brainid.communal.protocol.cas.ticket.TicketGrantingTicket;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS)
public interface ProxyGrantingTicket extends TicketGrantingTicket {

    String PROXY_GRANTING_TICKET_PREFIX = "PGT";

    String PROXY_GRANTING_TICKET_IOU_PREFIX = "PGTIOU";

    ProxyTicket grantProxyTicket(String id, Service service,
                                 ExpirationPolicy expirationPolicy,
                                 boolean onlyTrackMostRecentSession);

}
