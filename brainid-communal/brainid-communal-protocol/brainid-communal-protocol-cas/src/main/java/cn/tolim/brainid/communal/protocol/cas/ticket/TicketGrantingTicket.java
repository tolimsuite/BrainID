package cn.tolim.brainid.communal.protocol.cas.ticket;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import org.springframework.security.core.Authentication;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS)
public interface TicketGrantingTicket extends Ticket {

    String PREFIX = "TGT";

    @Override
    Authentication getAuthentication();

    ServiceTicket grantServiceTicket(String id, Service service,
                                     AppsCasDetails casDetails,
                                     ExpirationPolicy expirationPolicy,
                                     boolean credentialProvided,
                                     boolean onlyTrackMostRecentSession);

    Map<String, Service> getServices();

    Map<String, Service> getProxyGrantingTickets();

    void removeAllServices();

    boolean isRoot();

    TicketGrantingTicket getRoot();

    List<Authentication> getChainedAuthentications();

    Service getProxiedBy();

    default Collection<String> getDescendantTickets() {
        return new HashSet<>(0);
    }
}
