package cn.tolim.brainid.communal.protocol.cas.ticket.pgt;

import cn.tolim.brainid.communal.protocol.cas.ticket.ServiceTicket;

public interface ProxyTicket extends ServiceTicket {
    String PROXY_TICKET_PREFIX = "PT";
}
