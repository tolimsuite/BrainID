package cn.tolim.brainid.communal.protocol.cas.ticket;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import org.springframework.security.core.Authentication;

import java.io.Serializable;
import java.time.ZonedDateTime;

public interface Ticket extends Serializable, Comparable<Ticket> {

    String getId();

    boolean isExpired();

    Authentication getAuthentication();

    void update();

    ZonedDateTime getCreationTime();

    int getCountOfUses();

    ZonedDateTime getLastTimeUsed();

    ZonedDateTime getPreviousTimeUsed();

    AppsCasDetails getCasDetails();

}
