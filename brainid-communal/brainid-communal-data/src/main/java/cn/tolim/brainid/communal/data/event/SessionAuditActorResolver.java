package cn.tolim.brainid.communal.data.event;

import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

@Component
public class SessionAuditActorResolver implements AuditActorResolver {

    @Override
    public AuditActor resolve(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return AuditActor.NONE;
        }
        if (session.getAttribute(WebConstants.AUTHENTICATION) instanceof Authentication authentication
                && authentication.getPrincipal() instanceof UserDetails userDetails) {
            return new AuditActor(null, userDetails.getUsername(), null);
        }
        return AuditActor.NONE;
    }
}