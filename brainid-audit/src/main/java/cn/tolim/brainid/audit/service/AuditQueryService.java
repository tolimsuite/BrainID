package cn.tolim.brainid.audit.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.audit.repository.AuditEventRepository;
import cn.tolim.brainid.audit.repository.AuditQuery;

public final class AuditQueryService {

    private static final Comparator<AuditEvent> NEWEST_FIRST =
            Comparator.comparing(AuditEvent::occurredAt).thenComparingLong(AuditEvent::id).reversed();

    private final AuditEventRepository repository;

    public AuditQueryService(AuditEventRepository repository) {
        this.repository = repository;
    }

    public List<AuditEvent> search(AuditQuery query) {
        return repository.search(query);
    }

    public List<AuditEvent> loginHistory(String actorId, int limit) {
        List<AuditEvent> history = new ArrayList<>(loginEvents(actorId, AuditEventCodes.LOGIN_SUCCEEDED, limit));
        history.addAll(loginEvents(actorId, AuditEventCodes.LOGIN_FAILED, limit));
        history.sort(NEWEST_FIRST);
        return List.copyOf(history.subList(0, Math.min(limit, history.size())));
    }

    public List<AuditEvent> loginFailures(String actorId, int limit) {
        return loginEvents(actorId, AuditEventCodes.LOGIN_FAILED, limit);
    }

    public List<AuditEvent> adminEvents(String tenantId, int limit) {
        return repository.search(new AuditQuery(null, tenantId, null, null, null, null, limit));
    }

    private List<AuditEvent> loginEvents(String actorId, String eventCode, int limit) {
        return repository.search(new AuditQuery(actorId, null, eventCode, null, null, null, limit));
    }
}