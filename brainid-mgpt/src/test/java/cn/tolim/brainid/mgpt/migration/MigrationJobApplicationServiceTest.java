package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.migration.MigrationJob;
import cn.tolim.brainid.communal.data.migration.MigrationJobRepository;
import cn.tolim.brainid.communal.data.migration.MigrationJobStatus;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.mgpt.support.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MigrationJobApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-05-01T00:00:00Z");
    private static final String CSV_MAPPING = """
            {"users": {"username": "login", "email": "mail", "displayName": "name",
                       "status": "state"}}
            """;
    private static final String JDBC_MAPPING = """
            {"users": {"username": "login"}}
            """;

    private InMemoryMigrationJobRepository repository;
    private UserInfoService userInfoService;
    private InMemoryCsvSourceReader csvReader;
    private InMemoryJdbcSourceReader jdbcReader;
    private HistorySystemLogsService systemLogs;
    private MigrationJobApplicationService service;
    private UserInfo currentUser;
    private UserInfo otherTenantUser;

    @BeforeEach
    void setUp() {
        repository = new InMemoryMigrationJobRepository();
        userInfoService = mock(UserInfoService.class);
        OrganizationsService organizationsService = mock(OrganizationsService.class);
        GroupsService groupsService = mock(GroupsService.class);
        when(userInfoService.insert(any(UserInfo.class), anyBoolean())).thenReturn(true);
        csvReader = new InMemoryCsvSourceReader();
        jdbcReader = new InMemoryJdbcSourceReader();
        systemLogs = mock(HistorySystemLogsService.class);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        MigrationExecutor executor = new MigrationExecutor(userInfoService, organizationsService,
                groupsService, clock);
        service = new MigrationJobApplicationService(repository, executor, csvReader, jdbcReader,
                systemLogs, clock);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        otherTenantUser = new UserInfo();
        otherTenantUser.setId("admin-2");
        otherTenantUser.setUsername("other");
        otherTenantUser.setInstId("inst-2");
    }

    @Test
    void createCsvStoresAPendingJobWithItsMapping() {
        MigrationViews.JobDetailView created = service.createCsv(csvForm("Q3 import", false),
                currentUser);

        assertThat(created.id()).isNotBlank();
        assertThat(created.status()).isEqualTo("PENDING");
        assertThat(created.sourceType()).isEqualTo("CSV");
        assertThat(created.dryRun()).isFalse();
        assertThat(created.summary()).isNull();
        assertThat(created.source().fileName()).isEqualTo("users.csv");
        assertThat(created.mapping().users()).containsExactly(
                new MigrationViews.ColumnMapping("username", "login"),
                new MigrationViews.ColumnMapping("email", "mail"),
                new MigrationViews.ColumnMapping("displayName", "name"),
                new MigrationViews.ColumnMapping("status", "state"));
        assertThat(repository.count("inst-1")).isEqualTo(1);
        verify(systemLogs).insert(eq("migration_job"),
                eq("Migration job created: Q3 import"), eq("create"), eq("success"),
                eq(currentUser), eq("Migration job created: Q3 import"));
    }

    @Test
    void createCsvRejectsAMappedColumnMissingFromTheFile() {
        csvReader.columns = List.of("login");

        assertThatThrownBy(() -> service.createCsv(csvForm("Q3 import", false), currentUser))
                .isInstanceOfSatisfying(ValidationException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("MIGRATION_COLUMN_NOT_FOUND");
                    assertThat(exception.getMessage()).contains("mail");
                });
        assertThat(repository.count("inst-1")).isZero();
    }

    @Test
    void createCsvRequiresAFile() {
        MigrationViews.CsvMigrationForm form = new MigrationViews.CsvMigrationForm(
                "Q3 import", CSV_MAPPING, null, false);

        assertThatThrownBy(() -> service.createCsv(form, currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_CSV_FILE_REQUIRED"));
    }

    @Test
    void createJdbcRejectsAWritingQuery() {
        assertThatThrownBy(() -> service.createJdbc(jdbcRequest("delete from staff"),
                currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_JDBC_QUERY_NOT_READ_ONLY"));
        assertThat(repository.count("inst-1")).isZero();
    }

    @Test
    void startCompletesTheJobAndRecordsTheSummary() {
        MigrationViews.JobDetailView created = service.createCsv(csvForm("Q3 import", false),
                currentUser);

        MigrationViews.JobDetailView started = service.start(created.id(), null, currentUser);

        assertThat(started.status()).isEqualTo("COMPLETED");
        assertThat(started.startedDate()).isEqualTo(NOW);
        assertThat(started.completedDate()).isEqualTo(NOW);
        assertThat(started.summary().total()).isEqualTo(1);
        assertThat(started.summary().succeeded()).isEqualTo(1);
        assertThat(started.summary().skipped()).isZero();
        assertThat(started.summary().failed()).isZero();
        verify(userInfoService).insert(any(UserInfo.class), eq(true));
        verify(systemLogs).insert(eq("migration_job"),
                eq("Migration job completed: Q3 import"), eq("update"), eq("success"),
                eq(currentUser), eq("Migration job completed: Q3 import"));
    }

    @Test
    void dryRunCountsRowsWithoutImportingUsers() {
        MigrationViews.JobDetailView created = service.createCsv(csvForm("Q3 dry run", true),
                currentUser);

        MigrationViews.JobDetailView started = service.start(created.id(), null, currentUser);

        assertThat(started.status()).isEqualTo("COMPLETED");
        assertThat(started.dryRun()).isTrue();
        assertThat(started.summary().dryRun()).isTrue();
        assertThat(started.summary().total()).isEqualTo(1);
        assertThat(started.summary().succeeded()).isEqualTo(1);
        verify(userInfoService, never()).insert(any(UserInfo.class), anyBoolean());
    }

    @Test
    void startRejectsAJobThatIsNoLongerPending() {
        MigrationViews.JobDetailView created = service.createCsv(csvForm("Q3 import", false),
                currentUser);
        service.start(created.id(), null, currentUser);

        assertThatThrownBy(() -> service.start(created.id(), null, currentUser))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_JOB_NOT_PENDING"));
    }

    @Test
    void aFailedSourceLeavesTheJobRetryable() {
        MigrationViews.JobDetailView created = service.createJdbc(
                jdbcRequest("select login from staff"), currentUser);
        jdbcReader.failure = new ValidationException("MIGRATION_JDBC_READ_FAILED",
                "The JDBC source could not be read");

        assertThatThrownBy(() -> service.start(created.id(), new MigrationViews.RunRequest(
                "secret"), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_JDBC_READ_FAILED"));
        assertThat(service.job(created.id(), currentUser).status()).isEqualTo("FAILED");

        MigrationViews.JobDetailView retried = service.retry(created.id(),
                new MigrationViews.RunRequest("secret"), currentUser);

        assertThat(retried.status()).isEqualTo("COMPLETED");
        assertThat(retried.summary().succeeded()).isEqualTo(1);
        assertThat(jdbcReader.password).isEqualTo("secret");
    }

    @Test
    void startJdbcRequiresThePasswordToReadTheSource() {
        MigrationViews.JobDetailView created = service.createJdbc(
                jdbcRequest("select login from staff"), currentUser);

        assertThatThrownBy(() -> service.start(created.id(), null, currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_JDBC_PASSWORD_REQUIRED"));
        assertThat(service.job(created.id(), currentUser).status()).isEqualTo("FAILED");
        assertThat(jdbcReader.password).isNull();
    }

    @Test
    void cancelMarksTheJobFailed() {
        MigrationViews.JobDetailView created = service.createCsv(csvForm("Q3 import", false),
                currentUser);

        MigrationViews.JobDetailView cancelled = service.cancel(created.id(), currentUser);

        assertThat(cancelled.status()).isEqualTo("FAILED");
        assertThat(cancelled.summary().messages())
                .containsExactly("Cancelled before completion.");
        assertThatThrownBy(() -> service.cancel(created.id(), currentUser))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_JOB_NOT_CANCELLABLE"));
    }

    @Test
    void deleteRemovesACompletedJobAndAudits() {
        MigrationViews.JobDetailView created = service.createCsv(csvForm("Q3 import", false),
                currentUser);
        service.start(created.id(), null, currentUser);

        service.delete(created.id(), currentUser);

        assertThat(repository.count("inst-1")).isZero();
        assertThatThrownBy(() -> service.job(created.id(), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_JOB_NOT_FOUND"));
        verify(systemLogs).insert(eq("migration_job"),
                eq("Migration job deleted: Q3 import"), eq("delete"), eq("success"),
                eq(currentUser), eq("Migration job deleted: Q3 import"));
    }

    @Test
    void deleteRemovesAFailedJob() {
        MigrationViews.JobDetailView created = service.createJdbc(
                jdbcRequest("select login from staff"), currentUser);
        assertThatThrownBy(() -> service.start(created.id(), null, currentUser))
                .isInstanceOf(ValidationException.class);

        service.delete(created.id(), currentUser);

        assertThat(repository.count("inst-1")).isZero();
    }

    @Test
    void deleteRejectsAPendingJob() {
        MigrationViews.JobDetailView created = service.createCsv(csvForm("Q3 import", false),
                currentUser);

        assertThatThrownBy(() -> service.delete(created.id(), currentUser))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_JOB_NOT_DELETABLE"));
        assertThat(repository.count("inst-1")).isEqualTo(1);
        verify(systemLogs, never()).insert(eq("migration_job"), eq("Migration job deleted: "
                + "Q3 import"), eq("delete"), any(), any(), any());
    }

    @Test
    void aJobOfAnotherTenantIsNotFound() {
        MigrationViews.JobDetailView created = service.createCsv(csvForm("Q3 import", false),
                currentUser);

        assertThatThrownBy(() -> service.job(created.id(), otherTenantUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_JOB_NOT_FOUND"));
        PageResult<MigrationViews.JobView> page = service.jobs(null, null, otherTenantUser);
        assertThat(page.records()).isZero();
        assertThat(page.rows()).isEmpty();
    }

    private static MigrationViews.CsvMigrationForm csvForm(String name, boolean dryRun) {
        MultipartFile file = new MockMultipartFile("file", "users.csv", "text/csv",
                "login,mail\nsara,sara@example.com\n".getBytes(StandardCharsets.UTF_8));
        return new MigrationViews.CsvMigrationForm(name, CSV_MAPPING, file, dryRun);
    }

    private static MigrationViews.JdbcMigrationRequest jdbcRequest(String query) {
        return new MigrationViews.JdbcMigrationRequest("HR sync", "jdbc:postgresql://db/hr",
                "org.postgresql.Driver", "reader", query, null, JDBC_MAPPING, false);
    }

    private static final class InMemoryCsvSourceReader implements CsvSourceReader {

        private List<String> columns = List.of("login", "mail", "name", "state");

        @Override
        public CsvTable read(String content) {
            return new CsvTable(columns, List.of(new MigrationRow(2, Map.of("login", "sara"))));
        }
    }

    private static final class InMemoryJdbcSourceReader implements JdbcSourceReader {

        private RuntimeException failure;
        private String password;

        @Override
        public List<MigrationRow> read(JdbcSourceSpec spec, String password) {
            this.password = password;
            if (failure != null) {
                RuntimeException current = failure;
                failure = null;
                throw current;
            }
            return List.of(new MigrationRow(1, Map.of("login", "sara")));
        }
    }

    private static final class InMemoryMigrationJobRepository implements MigrationJobRepository {

        private final Map<String, MigrationJob> jobs = new LinkedHashMap<>();

        @Override
        public List<MigrationJob> page(String instId, int offset, int limit) {
            return jobs.values().stream()
                    .filter(job -> job.instId().equals(instId))
                    .sorted(Comparator.comparing(MigrationJob::createdDate).reversed())
                    .skip(offset)
                    .limit(limit)
                    .toList();
        }

        @Override
        public long count(String instId) {
            return jobs.values().stream().filter(job -> job.instId().equals(instId)).count();
        }

        @Override
        public MigrationJob find(String instId, String id) {
            MigrationJob job = jobs.get(id);
            return job != null && job.instId().equals(instId) ? job : null;
        }

        @Override
        public void insert(MigrationJob job) {
            jobs.put(job.id(), job);
        }

        @Override
        public boolean markRunning(String instId, String id, Instant startedDate) {
            return transition(instId, id, MigrationJobStatus.PENDING, MigrationJobStatus.RUNNING,
                    startedDate, null, null);
        }

        @Override
        public boolean restart(String instId, String id, Instant startedDate) {
            return transition(instId, id, MigrationJobStatus.FAILED, MigrationJobStatus.RUNNING,
                    startedDate, null, null);
        }

        @Override
        public boolean finish(String instId, String id, MigrationJobStatus status, String summary,
                              Instant completedDate) {
            return transition(instId, id, MigrationJobStatus.RUNNING, status,
                    Objects.requireNonNull(find(instId, id)).startedDate(), summary,
                    completedDate);
        }

        @Override
        public boolean cancel(String instId, String id, String summary, Instant completedDate) {
            MigrationJob job = find(instId, id);
            if (job == null || (job.status() != MigrationJobStatus.PENDING
                    && job.status() != MigrationJobStatus.RUNNING)) {
                return false;
            }
            jobs.put(id, new MigrationJob(job.id(), job.instId(), job.name(), job.sourceType(),
                    job.config(), job.mapping(), MigrationJobStatus.FAILED, summary,
                    job.createdBy(), job.createdDate(), job.startedDate(), completedDate));
            return true;
        }

        @Override
        public boolean delete(String instId, String id) {
            MigrationJob job = find(instId, id);
            if (job == null || (job.status() != MigrationJobStatus.COMPLETED
                    && job.status() != MigrationJobStatus.FAILED)) {
                return false;
            }
            jobs.remove(id);
            return true;
        }

        private boolean transition(String instId, String id, MigrationJobStatus expected,
                                   MigrationJobStatus status, Instant startedDate, String summary,
                                   Instant completedDate) {
            MigrationJob job = find(instId, id);
            if (job == null || job.status() != expected) {
                return false;
            }
            jobs.put(id, new MigrationJob(job.id(), job.instId(), job.name(), job.sourceType(),
                    job.config(), job.mapping(), status, summary, job.createdBy(),
                    job.createdDate(), startedDate, completedDate));
            return true;
        }
    }
}