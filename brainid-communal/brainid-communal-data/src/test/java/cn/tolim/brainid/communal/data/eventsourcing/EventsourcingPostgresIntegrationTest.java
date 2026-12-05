package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.support.PostgresTestConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIf("cn.tolim.brainid.communal.data.support.PostgresTestEnvironment#externalDatabaseConfigured")
@Tag("database")
@Tag("integration")
@SpringJUnitConfig(PostgresTestConfiguration.class)
class EventsourcingPostgresIntegrationTest {

    private static final String TENANT = "it-es-a";
    private static final String OTHER_TENANT = "it-es-b";
    private static final String PROJECTOR = "it-user-view";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private JdbcDomainEventRepository events;
    private JdbcProjectionCheckpointRepository checkpoints;
    private JdbcAggregateSnapshotRepository snapshots;
    private DomainEventStore store;
    private RecordingProjection projection;
    private String aggregateId;

    @BeforeEach
    void prepare() {
        prepareSchema();
        cleanRows();
        events = new JdbcDomainEventRepository(jdbcTemplate);
        checkpoints = new JdbcProjectionCheckpointRepository(jdbcTemplate);
        snapshots = new JdbcAggregateSnapshotRepository(jdbcTemplate);
        store = new DomainEventStore(events, snapshots, new SnapshotPolicy(2),
                Clock.fixed(Instant.parse("2026-02-01T10:15:30Z"), ZoneOffset.UTC));
        projection = new RecordingProjection(PROJECTOR);
        aggregateId = "it-user-" + UUID.randomUUID();
    }

    @Test
    void appendRejectsAStaleExpectedVersion() {
        store.append(TENANT, "user", aggregateId, 0L,
                List.of(EventDraft.of("USER_CREATED", Map.of("username", "ada"))), Actor.SYSTEM);

        assertThatThrownBy(() -> store.append(TENANT, "user", aggregateId, 0L,
                List.of(EventDraft.of("USER_UPDATED", Map.of("username", "ada"))), Actor.SYSTEM))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_VERSION_CONFLICT"));
        assertThat(events.currentVersion("user", aggregateId)).isEqualTo(1L);
    }

    @Test
    void duplicateAggregateVersionIsRejectedByTheUniqueIndex() {
        DomainEvent stored = store.append(TENANT, "user", aggregateId, 0L,
                List.of(EventDraft.of("USER_CREATED", Map.of("username", "ada"))),
                Actor.SYSTEM).getFirst();
        DomainEvent duplicate = new DomainEvent(UUID.randomUUID().toString(), 0L, TENANT, "user",
                aggregateId, stored.aggregateVersion(), "USER_UPDATED", "{}", null, "system",
                "system", stored.occurredDate());

        assertThatThrownBy(() -> events.insert(duplicate))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_VERSION_CONFLICT"));
    }

    @Test
    void checkpointsAreScopedPerTenantAndNeverRegress() {
        checkpoints.save(PROJECTOR, TENANT, 4L);
        checkpoints.save(PROJECTOR, OTHER_TENANT, 9L);
        checkpoints.save(PROJECTOR, TENANT, 2L);

        assertThat(checkpoints.position(PROJECTOR, TENANT)).isEqualTo(4L);
        assertThat(checkpoints.position(PROJECTOR, OTHER_TENANT)).isEqualTo(9L);
        assertThat(checkpoints.position(PROJECTOR, "it-es-missing")).isZero();
    }

    @Test
    void replayAppliesOnlyTheTenantStreamAndKeepsPerTenantCheckpoints() {
        DomainEvent owned = store.append(TENANT, "user", aggregateId, 0L,
                List.of(EventDraft.of("USER_CREATED", Map.of("username", "ada"))),
                Actor.SYSTEM).getFirst();
        DomainEvent foreign = store.append(OTHER_TENANT, "user", "it-user-" + UUID.randomUUID(),
                0L, List.of(EventDraft.of("USER_CREATED", Map.of("username", "bob"))),
                Actor.SYSTEM).getFirst();
        DomainEvent ownedChange = store.append(TENANT, "user", aggregateId, 1L,
                List.of(EventDraft.of("USER_UPDATED", Map.of("username", "ada"))),
                Actor.SYSTEM).getFirst();
        ReplayService service = new ReplayService(new ProjectionRegistry(List.of(projection)),
                events, checkpoints);

        ReplayService.ReplayOutcome outcome = service.replay(TENANT, PROJECTOR, 0L, false, 100);

        assertThat(outcome.applied()).isEqualTo(2L);
        assertThat(outcome.position()).isEqualTo(ownedChange.seq());
        assertThat(projection.appliedSeqs()).containsExactly(owned.seq(), ownedChange.seq())
                .doesNotContain(foreign.seq());
        assertThat(checkpoints.position(PROJECTOR, TENANT)).isEqualTo(ownedChange.seq());
        assertThat(checkpoints.position(PROJECTOR, OTHER_TENANT)).isZero();
    }

    @Test
    void snapshotsAreWrittenAtTheConfiguredVersionAndReadBack() {
        store.append(TENANT, "user", aggregateId, 0L,
                List.of(EventDraft.of("USER_CREATED", Map.of("username", "ada"))), Actor.SYSTEM);

        assertThat(snapshots.find("user", aggregateId)).isEmpty();

        store.append(TENANT, "user", aggregateId, 1L,
                List.of(EventDraft.of("USER_UPDATED", Map.of("displayName", "Ada"))),
                Actor.SYSTEM);

        assertThat(snapshots.find("user", aggregateId)).get().satisfies(snapshot -> {
            assertThat(snapshot.aggregateType()).isEqualTo("user");
            assertThat(snapshot.aggregateId()).isEqualTo(aggregateId);
            assertThat(snapshot.version()).isEqualTo(2L);
            assertThat(snapshot.stateJson()).isEqualTo("{\"displayName\":\"Ada\"}");
        });
    }

    private void prepareSchema() {
        jdbcTemplate.execute("""
                create table if not exists brainid_domain_event
                (
                    id                varchar(45)  not null,
                    seq               bigserial    not null,
                    instid            varchar(45)  not null,
                    aggregate_type    varchar(64)  not null,
                    aggregate_id      varchar(64)  not null,
                    aggregate_version bigint       not null,
                    event_type        varchar(128) not null,
                    payload           text         not null,
                    metadata          text         default null,
                    actorid           varchar(45)  default null,
                    actorname         varchar(128) default null,
                    occurreddate      timestamp    not null default current_timestamp,
                    primary key (id)
                )
                """);
        jdbcTemplate.execute("create unique index if not exists idx_brainid_domain_event_seq"
                + " on brainid_domain_event (seq)");
        jdbcTemplate.execute("create unique index if not exists"
                + " idx_brainid_domain_event_aggregate_type_aggregate_id_aggregate_version"
                + " on brainid_domain_event (aggregate_type, aggregate_id, aggregate_version)");
        jdbcTemplate.execute("""
                create table if not exists brainid_projection_checkpoint
                (
                    projector  varchar(64) not null,
                    instid     varchar(45) not null,
                    position   bigint      not null default 0,
                    updatedate timestamp,
                    primary key (projector, instid)
                )
                """);
        jdbcTemplate.execute("alter table brainid_projection_checkpoint"
                + " add column if not exists instid varchar(45)");
        jdbcTemplate.execute("alter table brainid_projection_checkpoint"
                + " drop constraint if exists brainid_projection_checkpoint_pkey");
        jdbcTemplate.execute("create unique index if not exists"
                + " idx_brainid_projection_checkpoint_projector_instid"
                + " on brainid_projection_checkpoint (projector, instid)");
        jdbcTemplate.execute("""
                create table if not exists brainid_aggregate_snapshot
                (
                    aggregate_type varchar(64) not null,
                    aggregate_id   varchar(64) not null,
                    version        bigint      not null,
                    state          text,
                    updatedate     timestamp,
                    primary key (aggregate_type, aggregate_id)
                )
                """);
    }

    private void cleanRows() {
        jdbcTemplate.update("delete from brainid_domain_event where instid like 'it-es-%'");
        jdbcTemplate.update(
                "delete from brainid_projection_checkpoint where instid like 'it-es-%'");
        jdbcTemplate.update(
                "delete from brainid_aggregate_snapshot where aggregate_id like 'it-user-%'");
    }
}