package cn.tolim.brainid.mgpt.eventsourcing;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.AggregateSnapshot;
import cn.tolim.brainid.communal.data.eventsourcing.AggregateSnapshotRepository;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventStore;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.eventsourcing.ReplayService;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupCommandService;
import cn.tolim.brainid.communal.data.eventsourcing.organization.OrganizationCommandService;
import cn.tolim.brainid.communal.data.eventsourcing.policy.PolicyCommandService;
import cn.tolim.brainid.communal.data.eventsourcing.user.UserCommandService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class EventsourcingApplicationService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_MAX_EVENTS = 500;
    private static final String MASK = "***";
    private static final List<String> SENSITIVE_KEY_MARKERS = List.of(
            "password", "secret", "token", "decipherable", "credential", "apikey");

    private final DomainEventStore eventStore;
    private final AggregateSnapshotRepository snapshots;
    private final ReplayService replayService;
    private final UserCommandService userCommandService;
    private final OrganizationCommandService organizationCommandService;
    private final GroupCommandService groupCommandService;
    private final PolicyCommandService policyCommandService;
    private final ActorResolver actorResolver;

    public EventsourcingApplicationService(DomainEventStore eventStore,
                                           AggregateSnapshotRepository snapshots,
                                           ReplayService replayService,
                                           UserCommandService userCommandService,
                                           OrganizationCommandService organizationCommandService,
                                           GroupCommandService groupCommandService,
                                           PolicyCommandService policyCommandService,
                                           ActorResolver actorResolver) {
        this.eventStore = eventStore;
        this.snapshots = snapshots;
        this.replayService = replayService;
        this.userCommandService = userCommandService;
        this.organizationCommandService = organizationCommandService;
        this.groupCommandService = groupCommandService;
        this.policyCommandService = policyCommandService;
        this.actorResolver = actorResolver;
    }

    public EventsourcingViews.Page<EventsourcingViews.EventView> events(
            String instId, String aggregateType, String aggregateId, String eventType,
            Integer page, Integer size, UserInfo currentUser) {
        String scopedInstId = scopedInst(instId, currentUser);
        int pageNumber = pageNumber(page);
        int pageSize = pageSize(size);
        long total = eventStore.count(scopedInstId, aggregateType, aggregateId, eventType);
        long offset = (long) (pageNumber - 1) * pageSize;
        List<EventsourcingViews.EventView> rows =
                eventStore.page(scopedInstId, aggregateType, aggregateId, eventType, pageSize,
                                offset)
                        .stream()
                        .map(EventsourcingApplicationService::eventView)
                        .toList();
        return new EventsourcingViews.Page<>(pageNumber, pageSize, total, rows);
    }

    public EventsourcingViews.AggregateHistory aggregateEvents(String aggregateType,
                                                               String aggregateId,
                                                               UserInfo currentUser) {
        List<DomainEvent> events = ownedEvents(aggregateType, aggregateId, currentUser);
        return new EventsourcingViews.AggregateHistory(aggregateType, aggregateId,
                events.getLast().aggregateVersion(),
                events.stream().map(EventsourcingApplicationService::eventView).toList());
    }

    public EventsourcingViews.AggregateState aggregateState(String aggregateType,
                                                            String aggregateId,
                                                            UserInfo currentUser) {
        List<DomainEvent> events = ownedEvents(aggregateType, aggregateId, currentUser);
        long version = events.getLast().aggregateVersion();
        Optional<AggregateSnapshot> snapshot = snapshots.find(aggregateType, aggregateId);
        return snapshot
                .map(found -> new EventsourcingViews.AggregateState(aggregateType, aggregateId,
                        version, found.version(), masked(found.stateJson()), found.updateDate()))
                .orElseGet(() -> new EventsourcingViews.AggregateState(aggregateType,
                        aggregateId, version, null, null, null));
    }

    public EventsourcingViews.ProjectionSummary projections(UserInfo currentUser) {
        String instId = scopedInst(null, currentUser);
        List<EventsourcingViews.ProjectionStatus> statuses =
                replayService.projections(instId).stream()
                        .map(status -> new EventsourcingViews.ProjectionStatus(status.name(),
                                status.position(), status.lag()))
                        .toList();
        return new EventsourcingViews.ProjectionSummary(statuses);
    }

    @Transactional
    public EventsourcingViews.ReplayResult replay(String projector,
                                                  EventsourcingViews.ReplayRequest request,
                                                  UserInfo currentUser) {
        String instId = scopedInst(request.instId(), currentUser);
        long fromPosition = request.fromPosition() == null ? 0L : request.fromPosition();
        boolean dryRun = Boolean.TRUE.equals(request.dryRun());
        int maxEvents = request.maxEvents() == null ? DEFAULT_MAX_EVENTS : request.maxEvents();
        ReplayService.ReplayOutcome outcome =
                replayService.replay(instId, projector, fromPosition, dryRun, maxEvents);
        return new EventsourcingViews.ReplayResult(outcome.projector(), outcome.fromPosition(),
                outcome.applied(), outcome.position(), outcome.dryRun());
    }

    @Transactional
    public EventsourcingViews.RebuildResult rebuild(String aggregateType, String aggregateId,
                                                    EventsourcingViews.RebuildRequest request,
                                                    UserInfo currentUser) {
        ownedEvents(aggregateType, aggregateId, currentUser);
        boolean dryRun = Boolean.TRUE.equals(request.dryRun());
        long applied = replayService.replayAggregate(request.projector(), aggregateType,
                aggregateId, dryRun);
        return new EventsourcingViews.RebuildResult(request.projector(), aggregateType,
                aggregateId, applied, dryRun);
    }

    @Transactional
    public EventsourcingViews.BootstrapResult bootstrap(UserInfo currentUser) {
        String instId = currentUser.getInstId();
        Actor actor = actorResolver.resolve();
        int users = userCommandService.bootstrapUser(instId);
        int organizations = organizationCommandService.bootstrapOrganization(instId);
        int groups = groupCommandService.bootstrapGroup(instId, actor);
        int policies = policyCommandService.bootstrapPolicy(instId, actor);
        return new EventsourcingViews.BootstrapResult(users, organizations, groups, policies);
    }

    private static String scopedInst(String instId, UserInfo currentUser) {
        String currentInst = currentUser.getInstId();
        if (currentInst == null || currentInst.isBlank()) {
            throw new ValidationException("EVENT_INSTANCE_MISMATCH",
                    "The current user has no institution to scope events");
        }
        if (instId != null && !instId.isBlank() && !instId.equals(currentInst)) {
            throw new ValidationException("EVENT_INSTANCE_MISMATCH",
                    "instId is scoped to the current user's institution");
        }
        return currentInst;
    }

    private List<DomainEvent> ownedEvents(String aggregateType, String aggregateId,
                                          UserInfo currentUser) {
        List<DomainEvent> events = eventStore.load(aggregateType, aggregateId);
        if (events.isEmpty() || !events.getFirst().instId().equals(currentUser.getInstId())) {
            throw new NotFoundException("AGGREGATE_NOT_FOUND",
                    "Aggregate was not found: " + aggregateType + '/' + aggregateId);
        }
        return events;
    }

    private static int pageNumber(Integer page) {
        return page == null || page < 1 ? 1 : page;
    }

    private static int pageSize(Integer size) {
        if (size == null || size < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private static EventsourcingViews.EventView eventView(DomainEvent event) {
        return new EventsourcingViews.EventView(event.id(), event.seq(), event.instId(),
                event.aggregateType(), event.aggregateId(), event.aggregateVersion(),
                event.eventType(), masked(event.payloadJson()), masked(event.metadataJson()),
                event.actorId(), event.actorName(), event.occurredDate());
    }

    // Stored events stay intact for projection and rebuild; only the API representation is masked.
    private static String masked(String json) {
        if (json == null || json.isBlank()) {
            return json;
        }
        Map<String, Object> payload = EventJson.readObject(json);
        payload.replaceAll((key, value) -> isSensitive(key) ? MASK : maskValue(value));
        return EventJson.write(payload);
    }

    private static Object maskValue(Object value) {
        if (value instanceof Map<?, ?> nested) {
            Map<String, Object> masked = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : nested.entrySet()) {
                String key = String.valueOf(entry.getKey());
                masked.put(key, isSensitive(key) ? MASK : maskValue(entry.getValue()));
            }
            return masked;
        }
        if (value instanceof List<?> elements) {
            List<Object> masked = new ArrayList<>(elements.size());
            for (Object element : elements) {
                masked.add(maskValue(element));
            }
            return masked;
        }
        return value;
    }

    private static boolean isSensitive(String key) {
        String normalized = key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return SENSITIVE_KEY_MARKERS.stream().anyMatch(normalized::contains);
    }
}