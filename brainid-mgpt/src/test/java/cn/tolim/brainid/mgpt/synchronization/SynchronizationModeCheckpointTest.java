package cn.tolim.brainid.mgpt.synchronization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.app.service.ConnectorsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.syncclient.SyncCheckpoint;
import cn.tolim.brainid.communal.data.syncclient.SyncCheckpointRepository;
import cn.tolim.brainid.communal.data.syncclient.SyncCheckpointResource;
import cn.tolim.brainid.communal.data.syncclient.SyncRunReportRepository;
import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchroAssociationService;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchronizersService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.SyncMode;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SynchronizationModeCheckpointTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final String SYNCHRONIZER_ID = "sync-1";
    private static final String SERVICE_NAME = "recordingSynchronizerService";

    private SynchronizersService synchronizersService;
    private ApplicationContext applicationContext;
    private FakeCheckpointRepository checkpoints;
    private FakeReportRepository reports;
    private RecordingSynchronizerService synchronizerService;
    private MutableClock clock;
    private SynchronizationApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        synchronizersService = mock(SynchronizersService.class);
        applicationContext = mock(ApplicationContext.class);
        checkpoints = new FakeCheckpointRepository();
        reports = new FakeReportRepository();
        synchronizerService = new RecordingSynchronizerService();
        clock = new MutableClock(NOW);
        Synchronizers synchronizer = new Synchronizers();
        synchronizer.setId(SYNCHRONIZER_ID);
        synchronizer.setName("LDAP sync");
        synchronizer.setService(SERVICE_NAME);
        synchronizer.setInstId("inst-1");
        when(synchronizersService.get(SYNCHRONIZER_ID, "inst-1")).thenReturn(synchronizer);
        when(applicationContext.containsBean(SERVICE_NAME)).thenReturn(true);
        when(applicationContext.getBean(SERVICE_NAME, ISynchronizerService.class))
                .thenReturn(synchronizerService);
        service = new SynchronizationApplicationService(
                mock(ConnectorsService.class),
                mock(SynchroAssociationService.class),
                synchronizersService,
                applicationContext,
                mock(PasswordReciprocal.class),
                mock(AdminDtoMapper.class),
                checkpoints,
                reports,
                clock);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setInstId("inst-1");
        currentUser.setUsername("admin");
    }

    @Test
    void incrementalRunStartsFromStoredCheckpointAndSavesProviderPosition() {
        checkpoints.save("inst-1", SYNCHRONIZER_ID, SyncCheckpointResource.USERS,
                "2026-01-01T00:00:00Z", NOW);
        synchronizerService.checkpointAfterRun = "1735689600";

        SynchronizationViews.SyncRunResponse response =
                service.execute(SYNCHRONIZER_ID, "incremental", currentUser);

        assertThat(synchronizerService.modeAtSync).isEqualTo(SyncMode.INCREMENTAL);
        assertThat(synchronizerService.checkpointAtSync).isEqualTo("2026-01-01T00:00:00Z");
        assertThat(checkpoints.lastValue(SyncCheckpointResource.USERS)).isEqualTo("1735689600");
        assertThat(checkpoints.lastValue(SyncCheckpointResource.ORGS)).isEqualTo(NOW.toString());
        assertThat(response.runs()).singleElement()
                .satisfies(run -> assertThat(run.usersCheckpoint()).isEqualTo("1735689600"));
    }

    @Test
    void incrementalRunWithoutProviderPositionRecordsTheRunStartInstant() {
        synchronizerService.onSync = () -> clock.advance(Duration.ofSeconds(90));

        SynchronizationViews.SyncRunResponse response =
                service.execute(SYNCHRONIZER_ID, "INCREMENTAL", currentUser);

        assertThat(synchronizerService.checkpointAtSync).isNull();
        assertThat(checkpoints.lastValue(SyncCheckpointResource.USERS)).isEqualTo(NOW.toString());
        assertThat(response.runs()).singleElement()
                .satisfies(run -> assertThat(run.mode()).isEqualTo("INCREMENTAL"));
    }

    @Test
    void failedRunLeavesCheckpointsUntouched() {
        synchronizerService.failure = new IllegalStateException("remote directory unavailable");

        assertThatThrownBy(() -> service.execute(SYNCHRONIZER_ID, "INCREMENTAL", currentUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Synchronizer execution failed");
        assertThat(checkpoints.savedValues()).isEmpty();
    }

    @Test
    void fullRunKeepsWorkingWithoutModeAndResetsProviderMode() {
        synchronizerService.onSync = () -> clock.advance(Duration.ofSeconds(30));

        SynchronizationViews.SyncRunResponse response =
                service.execute(SYNCHRONIZER_ID, null, currentUser);

        assertThat(synchronizerService.modeAtSync).isEqualTo(SyncMode.FULL);
        assertThat(response.runs()).singleElement()
                .satisfies(run -> assertThat(run.mode()).isEqualTo("FULL"));
        assertThat(synchronizerService.mode).isEqualTo(SyncMode.FULL);
        assertThat(checkpoints.lastValue(SyncCheckpointResource.USERS)).isEqualTo(NOW.toString());
        assertThat(checkpoints.lastValue(SyncCheckpointResource.ORGS)).isEqualTo(NOW.toString());
    }

    @Test
    void migrationRunKeepsTheIncrementalCheckpoints() {
        checkpoints.save("inst-1", SYNCHRONIZER_ID, SyncCheckpointResource.USERS,
                "2026-01-01T00:00:00Z", NOW);
        checkpoints.clearSaved();
        reports.users = 5L;
        reports.groups = 3L;

        service.execute(SYNCHRONIZER_ID, "MIGRATION", currentUser);

        assertThat(checkpoints.lastValue(SyncCheckpointResource.USERS))
                .isEqualTo("2026-01-01T00:00:00Z");
        assertThat(checkpoints.savedValues()).isEmpty();
    }

    @Test
    void migrationRunReportsCreatedAndUpdatedCounts() {
        reports.users = 5L;
        reports.groups = 3L;
        reports.processed = 4L;
        synchronizerService.onSync = () -> reports.users = 7L;

        SynchronizationViews.SyncRunResponse response =
                service.execute(SYNCHRONIZER_ID, "MIGRATION", currentUser);

        assertThat(response.runs()).singleElement().satisfies(run -> {
            assertThat(run.mode()).isEqualTo("MIGRATION");
            assertThat(run.report().created()).isEqualTo(2);
            assertThat(run.report().updated()).isEqualTo(2);
            assertThat(run.report().skipped()).isZero();
            assertThat(run.report().failed()).isZero();
        });
        assertThat(reports.migrationSummary).isEqualTo("created=2,updated=2,skipped=0,failed=0");
    }

    @Test
    void migrationRunNeverDeletesLocalObjects() {
        reports.users = 5L;
        reports.groups = 3L;
        reports.processed = 0L;

        SynchronizationViews.SyncRunResponse response =
                service.execute(SYNCHRONIZER_ID, "MIGRATION", currentUser);

        assertThat(response.runs()).singleElement()
                .satisfies(run -> assertThat(run.report().created()).isZero());
        assertThat(synchronizerService.modeAtSync).isEqualTo(SyncMode.MIGRATION);
    }

    @Test
    void checkpointsAreListedForTheSynchronizer() {
        checkpoints.save("inst-1", SYNCHRONIZER_ID, SyncCheckpointResource.USERS,
                "2026-01-01T00:00:00Z", NOW);

        SynchronizationViews.SyncCheckpointList list = service.checkpoints(
                SYNCHRONIZER_ID, currentUser);

        assertThat(list.synchronizerId()).isEqualTo(SYNCHRONIZER_ID);
        assertThat(list.checkpoints()).singleElement().satisfies(checkpoint -> {
            assertThat(checkpoint.resource()).isEqualTo("USERS");
            assertThat(checkpoint.lastValue()).isEqualTo("2026-01-01T00:00:00Z");
        });
    }

    @Test
    void deletingCheckpointForcesNextFullRunAndMissingCheckpointFails() {
        checkpoints.save("inst-1", SYNCHRONIZER_ID, SyncCheckpointResource.USERS,
                "2026-01-01T00:00:00Z", NOW);

        service.deleteCheckpoint(SYNCHRONIZER_ID, "users", currentUser);

        assertThat(checkpoints.lastValue(SyncCheckpointResource.USERS)).isNull();
        assertThatThrownBy(() -> service.deleteCheckpoint(
                SYNCHRONIZER_ID, "USERS", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("checkpoint was not found");
    }

    @Test
    void unknownModeAndResourceAreRejected() {
        assertThatThrownBy(() -> service.execute(SYNCHRONIZER_ID, "delayed", currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Unsupported synchronization mode");
        assertThatThrownBy(() -> service.deleteCheckpoint(
                SYNCHRONIZER_ID, "TEAMS", currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Unsupported synchronization checkpoint resource");
    }

    @Test
    void realtimeRunIsNoOpWithoutActiveSynchronizers() {
        when(synchronizersService.find("status = '1'")).thenReturn(List.of());

        service.runRealtimeIncremental();

        assertThat(synchronizerService.modeAtSync).isNull();
    }

    @Test
    void realtimeRunUsesIncrementalModeForActiveSynchronizers() {
        Synchronizers synchronizer = new Synchronizers();
        synchronizer.setId(SYNCHRONIZER_ID);
        synchronizer.setName("LDAP sync");
        synchronizer.setService(SERVICE_NAME);
        synchronizer.setInstId("inst-1");
        when(synchronizersService.find("status = '1'")).thenReturn(List.of(synchronizer));

        service.runRealtimeIncremental();

        assertThat(synchronizerService.modeAtSync).isEqualTo(SyncMode.INCREMENTAL);
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    private static final class FakeCheckpointRepository implements SyncCheckpointRepository {

        private final Map<SyncCheckpointResource, String> values =
                new EnumMap<>(SyncCheckpointResource.class);
        private final List<String> saved = new ArrayList<>();

        @Override
        public List<SyncCheckpoint> list(String instId, String syncId) {
            return values.entrySet().stream()
                    .map(entry -> new SyncCheckpoint(
                            "checkpoint-" + entry.getKey(), instId, syncId,
                            entry.getKey(), entry.getValue(), NOW))
                    .toList();
        }

        @Override
        public SyncCheckpoint find(String instId, String syncId,
                                   SyncCheckpointResource resource) {
            String value = values.get(resource);
            return value == null ? null : new SyncCheckpoint(
                    "checkpoint-" + resource, instId, syncId, resource, value, NOW);
        }

        @Override
        public void save(String instId, String syncId, SyncCheckpointResource resource,
                         String lastValue, Instant updatedAt) {
            values.put(resource, lastValue);
            saved.add(resource.name() + "=" + lastValue);
        }

        @Override
        public boolean delete(String instId, String syncId, SyncCheckpointResource resource) {
            return values.remove(resource) != null;
        }

        private String lastValue(SyncCheckpointResource resource) {
            return values.get(resource);
        }

        private List<String> savedValues() {
            return saved;
        }

        private void clearSaved() {
            saved.clear();
        }
    }

    private static final class FakeReportRepository implements SyncRunReportRepository {

        private long users;
        private long groups;
        private long processed;
        private String migrationSummary;

        @Override
        public long countUsers(String instId) {
            return users;
        }

        @Override
        public long countGroups(String instId) {
            return groups;
        }

        @Override
        public long countProcessedObjects(String instId, String syncId, Instant since) {
            return processed;
        }

        @Override
        public void recordMigrationSummary(String instId, String syncId, String syncName,
                                           int created, int updated, int skipped, int failed,
                                           Instant recordedAt) {
            migrationSummary = "created=" + created + ",updated=" + updated
                    + ",skipped=" + skipped + ",failed=" + failed;
        }
    }

    private static final class RecordingSynchronizerService implements ISynchronizerService {

        private SyncMode mode = SyncMode.FULL;
        private SyncMode modeAtSync;
        private String checkpoint;
        private String checkpointAtSync;
        private String checkpointAfterRun;
        private RuntimeException failure;
        private Runnable onSync = () -> {
        };

        @Override
        public void sync() {
            modeAtSync = mode;
            checkpointAtSync = checkpoint;
            onSync.run();
            if (failure != null) {
                throw failure;
            }
        }

        @Override
        public void setSynchronizer(Synchronizers synchronizer) {
        }

        @Override
        public void setSyncMode(SyncMode syncMode) {
            mode = syncMode;
        }

        @Override
        public void setIncrementalCheckpoint(String lastValue) {
            checkpoint = lastValue;
        }

        @Override
        public String checkpointAfterRun() {
            return checkpointAfterRun;
        }
    }
}