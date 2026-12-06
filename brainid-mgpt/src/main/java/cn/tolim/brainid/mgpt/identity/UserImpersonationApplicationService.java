package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicket;
import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicketStore;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class UserImpersonationApplicationService {

    private static final int DEFAULT_TTL_SECONDS = 60;

    private static final String EVENT_TYPE = "USER_IMPERSONATION_TICKET_ISSUED";

    private static final String AGGREGATE = "user";

    private final UserInfoService userInfoService;
    private final ConsoleScopeGuard scopeGuard;
    private final ImpersonationTicketStore ticketStore;
    private final AuditEventPublisher auditEventPublisher;
    private final Clock clock;

    public UserImpersonationApplicationService(UserInfoService userInfoService,
                                               ConsoleScopeGuard scopeGuard,
                                               ImpersonationTicketStore ticketStore,
                                               AuditEventPublisher auditEventPublisher,
                                               Clock clock) {
        this.userInfoService = userInfoService;
        this.scopeGuard = scopeGuard;
        this.ticketStore = ticketStore;
        this.auditEventPublisher = auditEventPublisher;
        this.clock = clock;
    }

    public ImpersonationTicketView impersonate(String targetUserId,
                                               ImpersonationRequest request,
                                               UserInfo currentUser) {
        if (!scopeGuard.isInstanceAdmin(currentUser)) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + targetUserId);
        }
        UserInfo target = userInfoService.get(targetUserId, currentUser.getInstId());
        if (target == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + targetUserId);
        }
        if (target.getId().equals(currentUser.getId())) {
            throw new ValidationException("USER_IMPERSONATION_SELF",
                    "An administrator cannot impersonate themselves");
        }
        if (target.getStatus() != ConstsStatus.ACTIVE) {
            throw new ValidationException("USER_IMPERSONATION_TARGET_INACTIVE",
                    "The target user is not active: " + targetUserId);
        }
        int ttlSeconds = request.ttlSeconds() == null ? DEFAULT_TTL_SECONDS : request.ttlSeconds();
        long issuedAt = clock.millis();
        ImpersonationTicket ticket = new ImpersonationTicket(
                UUID.randomUUID() + "." + UUID.randomUUID(),
                currentUser.getId(),
                currentUser.getUsername(),
                target.getId(),
                currentUser.getInstId(),
                request.reason().trim(),
                issuedAt,
                issuedAt + ttlSeconds * 1000L);
        ticketStore.save(ticket, ttlSeconds);
        auditEventPublisher.publish(currentUser.getInstId(), target.getOrgId(),
                currentUser.getId(), currentUser.getUsername(), EVENT_TYPE, AGGREGATE,
                target.getId(),
                Map.of("reason", ticket.reason(),
                        "expiresAt", Instant.ofEpochMilli(ticket.expiresAt()).toString()));
        return new ImpersonationTicketView(ticket.ticketId(), target.getId(), ttlSeconds);
    }
}