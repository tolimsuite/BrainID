package cn.tolim.brainid.mgpt.event;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.event.AuditActor;
import cn.tolim.brainid.communal.data.event.AuditActorResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Primary
@Component
public class ManagementAuditActorResolver implements AuditActorResolver {

    @Override
    public AuditActor resolve(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return AuditActor.NONE;
        }
        if (session.getAttribute(WebConstants.AUTHENTICATION) instanceof Authentication authentication
                && authentication.getPrincipal() instanceof SignPrincipal principal) {
            return new AuditActor(principal.getUserId(), principal.getUsername(),
                    principal.getInstId());
        }
        return AuditActor.NONE;
    }
}