package cn.tolim.brainid.communal.protocol.cas.ticket;

import cn.tolim.brainid.communal.protocol.cas.ticket.pgt.ProxyGrantingTicket;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import org.springframework.security.core.Authentication;

@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY)
public interface ServiceTicket extends Ticket {

    String PREFIX = "ST";

    Service getService();

    boolean isFromNewLogin();

    boolean isValidFor(Service service);

    ProxyGrantingTicket grantProxyGrantingTicket(String id,
                                                 Authentication authentication,
                                                 ExpirationPolicy expirationPolicy)
            throws Exception;
}
