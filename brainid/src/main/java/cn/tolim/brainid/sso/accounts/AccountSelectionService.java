package cn.tolim.brainid.sso.accounts;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.event.AuditActor;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AccountSelectionService {

    private static final Logger _logger = LoggerFactory.getLogger(AccountSelectionService.class);
    private static final String UNKNOWN_ACTOR = "anonymous";
    private static final String UNKNOWN_INSTANCE = "unknown";

    private final DeviceAccountStore accountStore;
    private final DeviceIdentifier deviceIdentifier;
    private final SessionManager sessionManager;
    private final AuditEventPublisher auditEventPublisher;

    public AccountSelectionService(DeviceAccountStore accountStore,
                                   DeviceIdentifier deviceIdentifier,
                                   SessionManager sessionManager,
                                   AuditEventPublisher auditEventPublisher) {
        this.accountStore = accountStore;
        this.deviceIdentifier = deviceIdentifier;
        this.sessionManager = sessionManager;
        this.auditEventPublisher = auditEventPublisher;
    }

    public void register(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof SignPrincipal principal)) {
            return;
        }
        String sessionId = principal.getSessionId();
        if (StringUtils.isBlank(sessionId)) {
            return;
        }
        String deviceId = deviceIdentifier.resolve(
                WebContext.getRequest(), WebContext.getResponse());
        UserInfo user = principal.getUserInfo();
        DeviceAccount account = new DeviceAccount(
                sessionId,
                principal.getUserId(),
                principal.getUsername(),
                user == null ? null : user.getDisplayName(),
                principal.getInstId(),
                System.currentTimeMillis());
        accountStore.save(deviceId, account);
        _logger.debug("Registered account {} for the browser", principal.getUsername());
    }

    public List<DeviceAccount> accounts(String deviceId) {
        List<DeviceAccount> active = new ArrayList<>();
        for (DeviceAccount account : accountStore.accounts(deviceId)) {
            if (sessionManager.get(account.sessionId()) == null) {
                accountStore.remove(deviceId, account.sessionId());
            } else {
                active.add(account);
            }
        }
        return active.stream()
                .sorted(Comparator.comparingLong(DeviceAccount::loginEpochMillis))
                .toList();
    }

    public Session switchTo(String deviceId, String sessionId, AuditActor actor) {
        DeviceAccount account = requireAccount(deviceId, sessionId);
        Session session = sessionManager.get(sessionId);
        if (session == null) {
            accountStore.remove(deviceId, sessionId);
            throw new NotFoundException("ACCOUNT_SESSION_EXPIRED",
                    "The selected account session has expired");
        }
        publishAudit("SESSION_ACCOUNT_SWITCHED", account, actor);
        return session;
    }

    public void remove(String deviceId, String sessionId, AuditActor actor) {
        DeviceAccount account = requireAccount(deviceId, sessionId);
        sessionManager.terminate(sessionId, account.userId(), account.username());
        accountStore.remove(deviceId, sessionId);
        publishAudit("SESSION_ACCOUNT_REMOVED", account, actor);
    }

    public void forget(HttpServletRequest request, Authentication authentication) {
        String deviceId = deviceIdentifier.readExisting(request);
        if (deviceId == null || authentication == null
                || !(authentication.getPrincipal() instanceof SignPrincipal principal)
                || StringUtils.isBlank(principal.getSessionId())) {
            return;
        }
        accountStore.remove(deviceId, principal.getSessionId());
    }

    private DeviceAccount requireAccount(String deviceId, String sessionId) {
        return accountStore.find(deviceId, sessionId)
                .orElseThrow(() -> new NotFoundException("DEVICE_ACCOUNT_NOT_FOUND",
                        "The account does not belong to the current browser"));
    }

    private void publishAudit(String eventType, DeviceAccount account, AuditActor actor) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("accountUserId", account.userId());
        payload.put("accountUsername", account.username());
        auditEventPublisher.publish(
                StringUtils.isBlank(account.instId()) ? UNKNOWN_INSTANCE : account.instId(),
                null,
                StringUtils.isBlank(actor.id()) ? UNKNOWN_ACTOR : actor.id(),
                StringUtils.isBlank(actor.name()) ? UNKNOWN_ACTOR : actor.name(),
                eventType,
                "session",
                StringUtils.defaultIfBlank(account.userId(),
                        StringUtils.defaultIfBlank(account.username(), UNKNOWN_ACTOR)),
                payload);
    }
}