package cn.tolim.brainid.audit.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventDraft;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.repository.AuditEventRepository;
import cn.tolim.brainid.audit.repository.AuditQuery;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.session.RowBounds;

public final class MybatisAuditEventRepository implements AuditEventRepository {

    private final AuditEventMapper events;

    public MybatisAuditEventRepository(AuditEventMapper events) {
        this.events = events;
    }

    @Override
    public AuditEvent append(AuditEventDraft draft) {
        AuditEventEntity entity = new AuditEventEntity();
        entity.setOccurredAt(draft.occurredAt());
        entity.setTraceId(draft.traceId());
        entity.setActorId(draft.actorId());
        entity.setEventCode(draft.eventCode());
        entity.setTargetType(draft.targetType());
        entity.setTargetId(draft.targetId());
        entity.setOutcome(draft.outcome().name());
        entity.setDetails(draft.details());
        events.insert(entity);
        return toEvent(entity);
    }

    @Override
    public Optional<AuditEvent> find(long id) {
        return Optional.ofNullable(events.selectById(id)).map(MybatisAuditEventRepository::toEvent);
    }

    @Override
    public List<AuditEvent> search(AuditQuery query) {
        LambdaQueryWrapper<AuditEventEntity> filter = filter(query);
        filter.orderByDesc(AuditEventEntity::getOccurredAt).orderByDesc(AuditEventEntity::getId);
        int offset = query.offset() == null ? 0 : query.offset();
        return events.selectList(filter, new RowBounds(offset, query.limit())).stream()
                .map(MybatisAuditEventRepository::toEvent)
                .toList();
    }

    @Override
    public long count(AuditQuery query) {
        return events.selectCount(filter(query));
    }

    private static LambdaQueryWrapper<AuditEventEntity> filter(AuditQuery query) {
        LambdaQueryWrapper<AuditEventEntity> filter = Wrappers.lambdaQuery();
        if (query.actorId() != null) {
            filter.eq(AuditEventEntity::getActorId, query.actorId());
        }
        if (query.eventCode() != null) {
            filter.eq(AuditEventEntity::getEventCode, query.eventCode());
        }
        if (query.eventCodes() != null && !query.eventCodes().isEmpty()) {
            filter.in(AuditEventEntity::getEventCode, query.eventCodes());
        }
        if (query.outcome() != null) {
            filter.eq(AuditEventEntity::getOutcome, query.outcome().name());
        }
        if (query.from() != null) {
            filter.ge(AuditEventEntity::getOccurredAt, query.from());
        }
        if (query.to() != null) {
            filter.le(AuditEventEntity::getOccurredAt, query.to());
        }
        if (query.keyword() != null) {
            String pattern = "%" + query.keyword() + "%";
            filter.apply(
                    "(event_code ILIKE {0} OR actor_id ILIKE {0} OR target_id ILIKE {0} OR details::text ILIKE {0})",
                    pattern);
        }
        return filter;
    }

    @Override
    public int purgeBefore(Instant cutoff) {
        return events.delete(Wrappers.<AuditEventEntity>lambdaQuery()
                .lt(AuditEventEntity::getOccurredAt, cutoff));
    }

    private static AuditEvent toEvent(AuditEventEntity entity) {
        return new AuditEvent(
                entity.getId(),
                entity.getOccurredAt(),
                entity.getTraceId(),
                entity.getActorId(),
                entity.getEventCode(),
                entity.getTargetType(),
                entity.getTargetId(),
                AuditOutcome.valueOf(entity.getOutcome()),
                entity.getDetails() == null ? Map.of() : entity.getDetails());
    }
}