package cn.tolim.brainid.communal.protocol.cas.ticket;

import org.springframework.security.core.Authentication;

import java.time.ZonedDateTime;

public interface TicketState {

    int getCountOfUses();

    ZonedDateTime getLastTimeUsed();

    ZonedDateTime getPreviousTimeUsed();

    ZonedDateTime getCreationTime();

    Authentication getAuthentication();

    TicketGrantingTicket getTicketGrantingTicket();

    void update();
}
