package cn.tolim.brainid.communal.protocol.cas.ticket;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import org.springframework.security.core.Authentication;

public class ProxyGrantingTicketIOUImpl extends ServiceTicketImpl implements Ticket {
    private static final long serialVersionUID = -4469960563289285371L;

    public ProxyGrantingTicketIOUImpl() {
    }

    public ProxyGrantingTicketIOUImpl(final String id, final Service service,
                                      final boolean credentialProvided) {

    }

    public ProxyGrantingTicketIOUImpl(Authentication authentication, AppsCasDetails casDetails) {
        this.authentication = authentication;
        this.casDetails = casDetails;
    }
}
