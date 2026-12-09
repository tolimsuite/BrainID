package cn.tolim.brainid.audit.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventDraft;

public interface AuditEventRepository {

    AuditEvent append(AuditEventDraft draft);

    Optional<AuditEvent> find(long id);

    List<AuditEvent> search(AuditQuery query);

    long count(AuditQuery query);

    int purgeBefore(Instant cutoff);
}