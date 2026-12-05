package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
public class CurrentActorResolver implements ActorResolver {

    @Override
    public Actor resolve() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            HttpSession session = servletAttributes.getRequest().getSession(false);
            if (session != null && session.getAttribute(WebConstants.AUTHENTICATION)
                    instanceof Authentication authentication) {
                return actorOf(authentication);
            }
        }
        return Actor.SYSTEM;
    }

    private static Actor actorOf(Authentication authentication) {
        // communal-data cannot depend on SignPrincipal, so the principal name is the actor identity.
        String name = authentication.getPrincipal() instanceof UserDetails userDetails
                ? userDetails.getUsername() : authentication.getName();
        return new Actor(name, name);
    }
}