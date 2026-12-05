package cn.tolim.brainid.communal.data.eventsourcing.organization;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventDraft;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventStore;
import cn.tolim.brainid.communal.data.eventsourcing.ProjectionDispatcher;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class OrganizationCommandService {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private final DomainEventStore eventStore;
    private final ProjectionDispatcher dispatcher;
    private final OrganizationsService organizationsService;

    public OrganizationCommandService(DomainEventStore eventStore, ProjectionDispatcher dispatcher,
                                      OrganizationsService organizationsService) {
        this.eventStore = eventStore;
        this.dispatcher = dispatcher;
        this.organizationsService = organizationsService;
    }

    public void create(String instId, Organizations organization, Actor actor) {
        if (organization.getId() == null || organization.getId().isBlank()) {
            organization.setId(ID_GENERATOR.generate());
        }
        List<DomainEvent> events = eventStore.append(instId, OrganizationEvents.AGGREGATE_TYPE,
                organization.getId(), 0L,
                List.of(draft(OrganizationEvents.ORGANIZATION_CREATED,
                        OrganizationEventPayloads.fullState(organization))), actor);
        dispatcher.applyInTransaction(events);
    }

    public void update(String instId, Organizations existing, Organizations change, Actor actor) {
        Organizations target = OrganizationEventPayloads.merge(existing, change);
        String eventType = orgPathChanged(existing, target)
                ? OrganizationEvents.ORGANIZATION_ORG_PATH_CHANGED
                : OrganizationEvents.ORGANIZATION_UPDATED;
        append(instId, existing, target.getId(),
                draft(eventType, OrganizationEventPayloads.fullState(target)), actor);
    }

    public void delete(String instId, List<String> organizationIds, Actor actor) {
        List<DomainEvent> events = new ArrayList<>();
        for (String organizationId : organizationIds) {
            long version = eventStore.currentVersion(OrganizationEvents.AGGREGATE_TYPE,
                    organizationId);
            List<EventDraft> drafts = new ArrayList<>();
            if (version == 0) {
                Organizations stored = organizationsService.get(organizationId, instId);
                if (stored != null) {
                    drafts.add(importDraft(stored));
                }
            }
            drafts.add(draft(OrganizationEvents.ORGANIZATION_DELETED,
                    Map.of("id", organizationId, "instId", instId)));
            events.addAll(eventStore.append(instId, OrganizationEvents.AGGREGATE_TYPE,
                    organizationId, version, drafts, actor));
        }
        dispatcher.applyInTransaction(events);
    }

    public void importOrganizations(String instId, List<Organizations> organizations,
                                    Actor actor) {
        List<DomainEvent> events = new ArrayList<>();
        for (Organizations organization : organizations) {
            if (organization.getId() == null || organization.getId().isBlank()) {
                organization.setId(ID_GENERATOR.generate());
            }
            events.addAll(eventStore.append(instId, OrganizationEvents.AGGREGATE_TYPE,
                    organization.getId(), 0L,
                    List.of(draft(OrganizationEvents.ORGANIZATION_IMPORTED,
                            OrganizationEventPayloads.fullState(organization))), actor));
        }
        dispatcher.applyInTransaction(events);
    }

    // Standalone wiring entry point, so it opens the transaction that DomainEventStore.append relies on.
    @Transactional
    public int bootstrapOrganization(String instId) {
        List<DomainEvent> events = new ArrayList<>();
        int imported = 0;
        for (Organizations stored : organizationsService.query(
                Query.builder().eq("instid", instId))) {
            if (eventStore.currentVersion(OrganizationEvents.AGGREGATE_TYPE, stored.getId()) != 0) {
                continue;
            }
            events.addAll(eventStore.append(instId, OrganizationEvents.AGGREGATE_TYPE,
                    stored.getId(), 0L, List.of(importDraft(stored)), Actor.SYSTEM));
            imported++;
        }
        if (!events.isEmpty()) {
            dispatcher.applyInTransaction(events);
        }
        return imported;
    }

    private void append(String instId, Organizations existing, String organizationId,
                        EventDraft change, Actor actor) {
        long version = eventStore.currentVersion(OrganizationEvents.AGGREGATE_TYPE, organizationId);
        List<EventDraft> drafts = new ArrayList<>();
        if (version == 0) {
            drafts.add(importDraft(existing));
        }
        drafts.add(change);
        dispatcher.applyInTransaction(eventStore.append(instId,
                OrganizationEvents.AGGREGATE_TYPE, organizationId, version, drafts, actor));
    }

    private static boolean orgPathChanged(Organizations existing, Organizations target) {
        return !Objects.equals(existing.getParentId(), target.getParentId())
                || !Objects.equals(existing.getCodePath(), target.getCodePath())
                || !Objects.equals(existing.getNamePath(), target.getNamePath());
    }

    private static EventDraft importDraft(Organizations stored) {
        return draft(OrganizationEvents.ORGANIZATION_IMPORTED,
                OrganizationEventPayloads.fullState(stored));
    }

    private static EventDraft draft(String eventType, Map<String, Object> payload) {
        return EventDraft.of(eventType, payload);
    }
}