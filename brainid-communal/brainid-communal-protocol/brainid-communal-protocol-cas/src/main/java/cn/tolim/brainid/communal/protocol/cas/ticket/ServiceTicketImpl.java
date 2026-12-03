package cn.tolim.brainid.communal.protocol.cas.ticket;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.protocol.cas.ticket.pgt.ProxyGrantingTicket;
import jakarta.persistence.Column;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.springframework.security.core.Authentication;

public class ServiceTicketImpl extends AbstractTicket implements ServiceTicket {

    private static final long serialVersionUID = -4223319704861765405L;

    @Column(name = "SERVICE", nullable = false, length = Integer.MAX_VALUE)
    private Service service;

    @Column(name = "FROM_NEW_LOGIN", nullable = false)
    private boolean fromNewLogin;

    @Column(name = "TICKET_ALREADY_GRANTED", nullable = false)
    private Boolean grantedTicketAlready = Boolean.FALSE;

    public ServiceTicketImpl() {
    }

    public ServiceTicketImpl(Authentication authentication) {
        this.authentication = authentication;
    }

    public ServiceTicketImpl(Authentication authentication, AppsCasDetails casDetails) {
        this.authentication = authentication;
        this.casDetails = casDetails;
    }

    @Override
    public boolean isValidFor(final Service serviceToValidate) {
        update();
        return serviceToValidate.matches(this.service);
    }

    @Override
    public boolean equals(final Object object) {
        if (object == null) {
            return false;
        }
        if (object == this) {
            return true;
        }

        final Ticket ticket = (Ticket) object;

        return new EqualsBuilder()
                .append(ticket.getId(), this.getId())
                .isEquals();
    }

    @Override
    public Service getService() {
        return service;
    }

    @Override
    public boolean isFromNewLogin() {
        return fromNewLogin;
    }

    @Override
    public ProxyGrantingTicket grantProxyGrantingTicket(String id, Authentication authentication,
                                                        ExpirationPolicy expirationPolicy) throws Exception {
        throw new UnsupportedOperationException(
                "Service tickets cannot grant proxy-granting tickets");
    }

}
