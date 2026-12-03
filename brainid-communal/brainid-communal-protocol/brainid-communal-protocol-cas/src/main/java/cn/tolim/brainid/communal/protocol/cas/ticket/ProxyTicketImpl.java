package cn.tolim.brainid.communal.protocol.cas.ticket;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import org.springframework.security.core.Authentication;

public class ProxyTicketImpl extends ServiceTicketImpl implements Ticket {
    private static final long serialVersionUID = -4469960563289285371L;

    private String targetService;

    public ProxyTicketImpl() {
    }

    public ProxyTicketImpl(final String id, final Service service,
                           final boolean credentialProvided) {

    }

    public ProxyTicketImpl(Authentication authentication, AppsCasDetails casDetails) {
        this(authentication, casDetails, null);
    }

    public ProxyTicketImpl(Authentication authentication, AppsCasDetails casDetails, String targetService) {
        this.authentication = authentication;
        this.casDetails = casDetails;
        this.targetService = targetService;
    }

    @Override
    public boolean isValidFor(final Service serviceToValidate) {
        update();
        return targetService != null
                && serviceToValidate != null
                && targetService.equals(serviceToValidate.getId());
    }

    public String getTargetService() {
        return targetService;
    }

    public void setTargetService(String targetService) {
        this.targetService = targetService;
    }
}
