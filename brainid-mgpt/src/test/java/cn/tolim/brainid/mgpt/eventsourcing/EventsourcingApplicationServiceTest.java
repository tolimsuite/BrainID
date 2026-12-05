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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventsourcingApplicationServiceTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-02-01T10:00:00Z");

    private final DomainEventStore eventStore = mock(DomainEventStore.class);
    private final AggregateSnapshotRepository snapshots = mock(AggregateSnapshotRepository.class);
    private final ReplayService replayService = mock(ReplayService.class);
    private final UserCommandService userCommandService = mock(UserCommandService.class);
    private final OrganizationCommandService organizationCommandService =
            mock(OrganizationCommandService.class);
    private final GroupCommandService groupCommandService = mock(GroupCommandService.class);
    private final PolicyCommandService policyCommandService = mock(PolicyCommandService.class);
    private final ActorResolver actorResolver = mock(ActorResolver.class);
    private final EventsourcingApplicationService service =
            new EventsourcingApplicationService(eventStore, snapshots, replayService,
                    userCommandService, organizationCommandService, groupCommandService,
                    policyCommandService, actorResolver);

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void bootstrapImportsEveryIdentityAggregate() {
        when(actorResolver.resolve()).thenReturn(new Actor("admin-1", "admin"));
        when(userCommandService.bootstrapUser("inst-1")).thenReturn(2);
        when(organizationCommandService.bootstrapOrganization("inst-1")).thenReturn(3);
        when(groupCommandService.bootstrapGroup("inst-1", new Actor("admin-1", "admin")))
                .thenReturn(4);
        when(policyCommandService.bootstrapPolicy("inst-1", new Actor("admin-1", "admin")))
                .thenReturn(5);

        EventsourcingViews.BootstrapResult result = service.bootstrap(currentUser);

        assertThat(result.users()).isEqualTo(2);
        assertThat(result.organizations()).isEqualTo(3);
        assertThat(result.groups()).isEqualTo(4);
        assertThat(result.policies()).isEqualTo(5);
    }

    @Test
    void eventsAreScopedToTheCurrentInstitution() {
        when(eventStore.count("inst-1", "User", null, null)).thenReturn(2L);
        when(eventStore.page("inst-1", "User", null, null, 20, 0L))
                .thenReturn(List.of(event(1L, "inst-1", "{}")));

        EventsourcingViews.Page<EventsourcingViews.EventView> page =
                service.events(null, "User", null, null, null, null, currentUser);

        assertThat(page.total()).isEqualTo(2L);
        assertThat(page.rows()).singleElement()
                .satisfies(row -> assertThat(row.instId()).isEqualTo("inst-1"));
    }

    @Test
    void eventsRejectForeignInstId() {
        assertThatThrownBy(
                () -> service.events("inst-2", null, null, null, 1, 10, currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_INSTANCE_MISMATCH"));
    }

    @Test
    void eventsMaskCredentialKeysInThePayloadAndMetadata() {
        Map<String, Object> payload = Map.of(
                "username", "alice",
                "password", "$2a$10$hash",
                "decipherable", "secret-plan-text",
                "sharedSecret", "otp-seed",
                "clientSecret", "client-value",
                "credentials", "credential-value");
        when(eventStore.count("inst-1", null, null, null)).thenReturn(1L);
        when(eventStore.page("inst-1", null, null, null, 20, 0L))
                .thenReturn(List.of(event(1L, "inst-1", EventJson.write(payload),
                        EventJson.write(Map.of("accessToken", "token-value", "trace", "t-1")))));

        EventsourcingViews.Page<EventsourcingViews.EventView> page =
                service.events(null, null, null, null, null, null, currentUser);

        Map<String, Object> maskedPayload = EventJson.readObject(page.rows().getFirst().payload());
        assertThat(maskedPayload)
                .containsEntry("username", "alice")
                .containsEntry("password", "***")
                .containsEntry("decipherable", "***")
                .containsEntry("sharedSecret", "***")
                .containsEntry("clientSecret", "***")
                .containsEntry("credentials", "***");
        assertThat(EventJson.readObject(page.rows().getFirst().metadata()))
                .containsEntry("accessToken", "***")
                .containsEntry("trace", "t-1");
    }

    @Test
    void eventsMaskCredentialsNestedInObjectsAndLists() {
        Map<String, Object> payload = Map.of(
                "id", "user-1",
                "profile", Map.of("email", "alice@example.test", "passwordHash", "hash"),
                "items", List.of(Map.of("token", "t-1")));
        when(eventStore.count("inst-1", null, null, null)).thenReturn(1L);
        when(eventStore.page("inst-1", null, null, null, 20, 0L))
                .thenReturn(List.of(event(1L, "inst-1", EventJson.write(payload))));

        EventsourcingViews.EventView view = service
                .events(null, null, null, null, null, null, currentUser).rows().getFirst();

        assertThat(view.payload()).contains("\"passwordHash\":\"***\"")
                .contains("\"token\":\"***\"")
                .contains("\"email\":\"alice@example.test\"");
    }

    @Test
    void aggregateHistoryMasksCredentialKeys() {
        when(eventStore.load("user", "user-1")).thenReturn(List.of(event(1L, "inst-1",
                EventJson.write(Map.of("password", "$2a$10$hash", "username", "alice")))));

        EventsourcingViews.AggregateHistory history =
                service.aggregateEvents("user", "user-1", currentUser);

        assertThat(EventJson.readObject(history.events().getFirst().payload()))
                .containsEntry("password", "***")
                .containsEntry("username", "alice");
    }

    @Test
    void aggregateStateReportsVersionAndSnapshot() {
        when(eventStore.load("User", "user-1"))
                .thenReturn(List.of(event(1L, "inst-1"), event(2L, "inst-1")));
        when(snapshots.find("User", "user-1")).thenReturn(Optional.of(
                new AggregateSnapshot("User", "user-1", 2L, "{\"name\":\"Ada\"}", OCCURRED_AT)));

        EventsourcingViews.AggregateState state =
                service.aggregateState("User", "user-1", currentUser);

        assertThat(state.version()).isEqualTo(2L);
        assertThat(state.snapshotVersion()).isEqualTo(2L);
        assertThat(state.snapshotState()).isEqualTo("{\"name\":\"Ada\"}");
    }

    @Test
    void aggregateStateMasksCredentialsInTheSnapshot() {
        when(eventStore.load("User", "user-1")).thenReturn(List.of(event(1L, "inst-1")));
        when(snapshots.find("User", "user-1")).thenReturn(Optional.of(new AggregateSnapshot(
                "User", "user-1", 1L, "{\"password\":\"$2a$10$hash\",\"name\":\"Ada\"}",
                OCCURRED_AT)));

        EventsourcingViews.AggregateState state =
                service.aggregateState("User", "user-1", currentUser);

        assertThat(EventJson.readObject(state.snapshotState()))
                .containsEntry("password", "***")
                .containsEntry("name", "Ada");
    }

    @Test
    void aggregateStateOmitsSnapshotWhenAbsent() {
        when(eventStore.load("User", "user-1")).thenReturn(List.of(event(1L, "inst-1")));
        when(snapshots.find("User", "user-1")).thenReturn(Optional.empty());

        EventsourcingViews.AggregateState state =
                service.aggregateState("User", "user-1", currentUser);

        assertThat(state.version()).isEqualTo(1L);
        assertThat(state.snapshotVersion()).isNull();
        assertThat(state.snapshotState()).isNull();
    }

    @Test
    void foreignAggregateIsReportedAsNotFound() {
        when(eventStore.load("User", "user-1")).thenReturn(List.of(event(1L, "inst-2")));

        assertThatThrownBy(() -> service.aggregateState("User", "user-1", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("AGGREGATE_NOT_FOUND"));
    }

    @Test
    void projectionsReportPositionsOfTheCurrentTenant() {
        when(replayService.projections("inst-1")).thenReturn(
                List.of(new ReplayService.ProjectionStatus("user-view", 2L, 1L)));

        EventsourcingViews.ProjectionSummary summary = service.projections(currentUser);

        assertThat(summary.projections()).singleElement().satisfies(status -> {
            assertThat(status.name()).isEqualTo("user-view");
            assertThat(status.position()).isEqualTo(2L);
            assertThat(status.lag()).isEqualTo(1L);
        });
        verify(replayService).projections("inst-1");
    }

    @Test
    void projectionsRejectUsersWithoutAnInstitution() {
        currentUser.setInstId(" ");

        assertThatThrownBy(() -> service.projections(currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_INSTANCE_MISMATCH"));
    }

    @Test
    void replayDefaultsFromTheStartWithoutDryRun() {
        when(replayService.replay("inst-1", "user-view", 0L, false, 500))
                .thenReturn(new ReplayService.ReplayOutcome("user-view", 0L, false, 3L, 3L));

        EventsourcingViews.ReplayResult result = service.replay("user-view",
                new EventsourcingViews.ReplayRequest(null, null, null, null), currentUser);

        assertThat(result.applied()).isEqualTo(3L);
        assertThat(result.position()).isEqualTo(3L);
        assertThat(result.dryRun()).isFalse();
        verify(replayService).replay("inst-1", "user-view", 0L, false, 500);
    }

    @Test
    void replayAcceptsTheCurrentInstitution() {
        when(replayService.replay("inst-1", "user-view", 4L, true, 10))
                .thenReturn(new ReplayService.ReplayOutcome("user-view", 4L, true, 2L, 4L));

        EventsourcingViews.ReplayResult result = service.replay("user-view",
                new EventsourcingViews.ReplayRequest(4L, true, 10, "inst-1"), currentUser);

        assertThat(result.applied()).isEqualTo(2L);
        assertThat(result.dryRun()).isTrue();
    }

    @Test
    void replayRejectsForeignInstId() {
        assertThatThrownBy(() -> service.replay("user-view",
                new EventsourcingViews.ReplayRequest(null, null, null, "inst-2"), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_INSTANCE_MISMATCH"));
    }

    @Test
    void rebuildRejectsForeignAggregateBeforeReplaying() {
        when(eventStore.load("User", "user-1")).thenReturn(List.of(event(1L, "inst-2")));

        assertThatThrownBy(() -> service.rebuild("User", "user-1",
                new EventsourcingViews.RebuildRequest("user-view", true), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("AGGREGATE_NOT_FOUND"));
    }

    @Test
    void rebuildReplaysTheAggregateWithTheRequestedProjector() {
        when(eventStore.load("User", "user-1")).thenReturn(List.of(event(1L, "inst-1")));
        when(replayService.replayAggregate("user-view", "User", "user-1", false)).thenReturn(1L);

        EventsourcingViews.RebuildResult result = service.rebuild("User", "user-1",
                new EventsourcingViews.RebuildRequest("user-view", null), currentUser);

        assertThat(result.applied()).isEqualTo(1L);
        assertThat(result.projector()).isEqualTo("user-view");
        verify(replayService).replayAggregate("user-view", "User", "user-1", false);
    }

    private static DomainEvent event(long version, String instId) {
        return event(version, instId, "{}");
    }

    private static DomainEvent event(long version, String instId, String payloadJson) {
        return event(version, instId, payloadJson, null);
    }

    private static DomainEvent event(long version, String instId, String payloadJson,
                                     String metadataJson) {
        return new DomainEvent("event-" + version, version, instId, "User", "user-1", version,
                "UserChanged", payloadJson, metadataJson, "admin-1", "Admin", OCCURRED_AT);
    }
}