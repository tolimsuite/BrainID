package cn.tolim.brainid.sso.impersonation;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsRoles;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicket;
import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicketStore;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

@Service
public class ImpersonationService {

    private static final String EVENT_TYPE = "USER_IMPERSONATION_STARTED";

    private static final String AGGREGATE = "user";

    private static final String BEARER_TYPE = "Bearer";

    private final ImpersonationTicketStore ticketStore;
    private final UserInfoService userInfoService;
    private final SessionManager sessionManager;
    private final AbstractAuthenticationRealm authenticationRealm;
    private final AuthTokenService authTokenService;
    private final AuthJwkConfig authJwkConfig;
    private final AuditEventPublisher auditEventPublisher;

    public ImpersonationService(ImpersonationTicketStore ticketStore,
                                UserInfoService userInfoService,
                                SessionManager sessionManager,
                                AbstractAuthenticationRealm authenticationRealm,
                                AuthTokenService authTokenService,
                                AuthJwkConfig authJwkConfig,
                                AuditEventPublisher auditEventPublisher) {
        this.ticketStore = ticketStore;
        this.userInfoService = userInfoService;
        this.sessionManager = sessionManager;
        this.authenticationRealm = authenticationRealm;
        this.authTokenService = authTokenService;
        this.authJwkConfig = authJwkConfig;
        this.auditEventPublisher = auditEventPublisher;
    }

    public ImpersonationViews.Consumption consume(String ticketValue) {
        ImpersonationTicket ticket = ticketStore.consume(ticketValue);
        if (ticket == null) {
            throw new UnauthorizedException("IMPERSONATION_TICKET_INVALID",
                    "The impersonation ticket is invalid or expired");
        }
        UserInfo target = userInfoService.get(ticket.targetId(), ticket.instId());
        if (target == null || target.getStatus() != ConstsStatus.ACTIVE) {
            throw new UnauthorizedException("IMPERSONATION_TICKET_INVALID",
                    "The impersonation ticket is invalid or expired");
        }
        Session session = new Session();
        UsernamePasswordAuthenticationToken authentication = authenticate(target, session);
        session.setAuthentication(authentication);
        sessionManager.create(session.getId(), session);
        String token = authTokenService.genJwt(authentication);
        auditEventPublisher.publish(ticket.instId(), target.getOrgId(), ticket.actorId(),
                ticket.actorName(), EVENT_TYPE, AGGREGATE, target.getId(),
                Map.of("reason", ticket.reason(), "actorId", ticket.actorId()));
        return new ImpersonationViews.Consumption(
                token,
                BEARER_TYPE,
                authJwkConfig.getExpires(),
                target.getId(),
                target.getUsername(),
                target.getDisplayName(),
                ticket.actorId(),
                ticket.reason());
    }

    private UsernamePasswordAuthenticationToken authenticate(UserInfo target, Session session) {
        SignPrincipal principal = new SignPrincipal(target, session);
        Set<GrantedAuthority> authorities = authenticationRealm.grantAuthority(target);
        principal.setGrantedAuthority(authorities);
        principal.setRoleAdministrators(authorities.contains(ConstsRoles.ROLE_ADMINISTRATORS));
        principal.setGrantedAuthorityApps(authenticationRealm.queryAuthorizedApps(
                target, principal.isRoleAdministrators()));
        return new UsernamePasswordAuthenticationToken(
                principal, "IMPERSONATION", authorities);
    }
}