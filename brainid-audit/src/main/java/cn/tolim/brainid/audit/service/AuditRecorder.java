package cn.tolim.brainid.audit.service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventDraft;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.repository.AuditEventRepository;
import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;

public final class AuditRecorder {

    private final AuditEventRepository repository;

    public AuditRecorder(AuditEventRepository repository) {
        this.repository = repository;
    }

    public AuditEvent record(
            String eventCode,
            AuditOutcome outcome,
            String targetType,
            String targetId,
            Map<String, Object> details) {
        Optional<RequestContext> context = RequestContexts.current();
        Map<String, Object> enriched = details;
        Optional<String> clientIp = context.map(RequestContext::clientIp);
        if (clientIp.isPresent() && !details.containsKey("ip")) {
            enriched = new LinkedHashMap<>(details);
            enriched.put("ip", clientIp.get());
        }
        AuditEventDraft draft = new AuditEventDraft(
                Instant.now(),
                context.map(RequestContext::traceId).orElse(null),
                context.map(RequestContext::subjectId).orElse(null),
                eventCode,
                targetType,
                targetId,
                outcome,
                enriched);
        return repository.append(draft);
    }
}