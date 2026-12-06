package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.migration.MigrationJob;
import cn.tolim.brainid.communal.data.migration.MigrationJobRepository;
import cn.tolim.brainid.communal.data.migration.MigrationJobStatus;
import cn.tolim.brainid.communal.data.migration.MigrationSourceType;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class MigrationJobApplicationService {

    static final int MAX_CSV_BYTES = 5 * 1024 * 1024;
    static final int MAX_ROWS = 50_000;
    private static final String AUDIT_TOPIC = "migration_job";
    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private final MigrationJobRepository repository;
    private final MigrationExecutor executor;
    private final CsvSourceReader csvSourceReader;
    private final JdbcSourceReader jdbcSourceReader;
    private final HistorySystemLogsService systemLogs;
    private final Clock clock;

    public MigrationJobApplicationService(MigrationJobRepository repository,
                                          MigrationExecutor executor,
                                          CsvSourceReader csvSourceReader,
                                          JdbcSourceReader jdbcSourceReader,
                                          HistorySystemLogsService systemLogs,
                                          Clock clock) {
        this.repository = repository;
        this.executor = executor;
        this.csvSourceReader = csvSourceReader;
        this.jdbcSourceReader = jdbcSourceReader;
        this.systemLogs = systemLogs;
        this.clock = clock;
    }

    @Transactional
    public MigrationViews.JobDetailView createCsv(MigrationViews.CsvMigrationForm form,
                                                  UserInfo currentUser) {
        MigrationMapping mapping = MigrationMapping.parse(form.mapping());
        MultipartFile file = form.file();
        if (file == null || file.isEmpty()) {
            throw new ValidationException("MIGRATION_CSV_FILE_REQUIRED", "A CSV file is required");
        }
        String fileName = file.getOriginalFilename();
        if (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new ValidationException("MIGRATION_CSV_FILE_TYPE",
                    "Only .csv files are supported");
        }
        if (file.getSize() > MAX_CSV_BYTES) {
            throw new ValidationException("MIGRATION_CSV_FILE_TOO_LARGE",
                    "The CSV file exceeds the " + (MAX_CSV_BYTES / 1024 / 1024) + " MB limit");
        }
        String content = readContent(file);
        CsvTable table = csvSourceReader.read(content);
        requireColumns(mapping, table.columns());
        requireRowLimit(table.rows().size());
        String config = write(new MigrationConfigs.CsvConfig(fileName, content,
                Boolean.TRUE.equals(form.dryRun())));
        return store(form.name().trim(), MigrationSourceType.CSV, config, write(mapping),
                currentUser);
    }

    @Transactional
    public MigrationViews.JobDetailView createJdbc(MigrationViews.JdbcMigrationRequest request,
                                                   UserInfo currentUser) {
        MigrationMapping mapping = MigrationMapping.parse(request.mapping());
        JdbcSourceSpec spec = JdbcSourceSpec.of(request.driverClass(), request.url(),
                request.username(), request.query(), request.table());
        String config = write(new MigrationConfigs.JdbcConfig(spec.driverClass(), spec.url(),
                spec.username(), spec.query(), Boolean.TRUE.equals(request.dryRun())));
        return store(request.name().trim(), MigrationSourceType.JDBC, config, write(mapping),
                currentUser);
    }

    @Transactional(readOnly = true)
    public PageResult<MigrationViews.JobView> jobs(Integer page, Integer size,
                                                   UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        long records = repository.count(currentUser.getInstId());
        List<MigrationViews.JobView> rows = repository
                .page(currentUser.getInstId(), window.offset(), window.size())
                .stream()
                .map(this::jobView)
                .toList();
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    @Transactional(readOnly = true)
    public MigrationViews.JobDetailView job(String id, UserInfo currentUser) {
        return detail(requireJob(id, currentUser));
    }

    public MigrationViews.JobDetailView start(String id, MigrationViews.RunRequest request,
                                              UserInfo currentUser) {
        MigrationJob job = requireJob(id, currentUser);
        if (!repository.markRunning(job.instId(), job.id(), clock.instant())) {
            throw new ConflictException("MIGRATION_JOB_NOT_PENDING",
                    "The migration job is not pending: " + id);
        }
        return run(requireJob(id, currentUser), request, currentUser);
    }

    public MigrationViews.JobDetailView retry(String id, MigrationViews.RunRequest request,
                                              UserInfo currentUser) {
        MigrationJob job = requireJob(id, currentUser);
        if (!repository.restart(job.instId(), job.id(), clock.instant())) {
            throw new ConflictException("MIGRATION_JOB_NOT_RETRYABLE",
                    "The migration job is not failed: " + id);
        }
        return run(requireJob(id, currentUser), request, currentUser);
    }

    public MigrationViews.JobDetailView cancel(String id, UserInfo currentUser) {
        MigrationJob job = requireJob(id, currentUser);
        String summary = write(new MigrationRunSummary(0, 0, 0, 0, dryRun(job),
                List.of("Cancelled before completion.")));
        if (!repository.cancel(job.instId(), job.id(), summary, clock.instant())) {
            throw new ConflictException("MIGRATION_JOB_NOT_CANCELLABLE",
                    "The migration job cannot be cancelled: " + id);
        }
        MigrationJob cancelled = requireJob(id, currentUser);
        audit("Migration job cancelled: " + cancelled.name(), ConstsAct.UPDATE, currentUser);
        return detail(cancelled);
    }

    public void delete(String id, UserInfo currentUser) {
        MigrationJob job = requireJob(id, currentUser);
        if (!repository.delete(job.instId(), job.id())) {
            throw new ConflictException("MIGRATION_JOB_NOT_DELETABLE",
                    "Only completed or failed migration jobs can be deleted: " + id);
        }
        audit("Migration job deleted: " + job.name(), ConstsAct.DELETE, currentUser);
    }

    // The run stays non-transactional so imported rows and the final status survive a partial failure.
    private MigrationViews.JobDetailView run(MigrationJob job, MigrationViews.RunRequest request,
                                             UserInfo currentUser) {
        MigrationMapping mapping = read(job.mapping(), MigrationMapping.class, job.id());
        MigrationRunSummary summary;
        try {
            SourceData source = readSource(job, request);
            requireRowLimit(source.rows().size());
            if (source.columns() != null) {
                requireColumns(mapping, source.columns());
            }
            summary = executor.execute(job.instId(), currentUser.getUsername(), mapping,
                    source.rows(), source.dryRun());
        } catch (RuntimeException exception) {
            // The job must leave RUNNING when the source fails, so a later retry can record the outcome.
            repository.finish(job.instId(), job.id(), MigrationJobStatus.FAILED,
                    write(new MigrationRunSummary(0, 0, 0, 0, dryRun(job),
                            List.of("The migration source could not be read."))),
                    clock.instant());
            throw exception;
        }
        if (repository.finish(job.instId(), job.id(), MigrationJobStatus.COMPLETED,
                write(summary), clock.instant())) {
            audit("Migration job completed: " + job.name(), ConstsAct.UPDATE, currentUser);
        }
        return detail(requireJob(job.id(), currentUser));
    }

    private SourceData readSource(MigrationJob job, MigrationViews.RunRequest request) {
        return switch (job.sourceType()) {
            case CSV -> {
                MigrationConfigs.CsvConfig config =
                        read(job.config(), MigrationConfigs.CsvConfig.class, job.id());
                CsvTable table = csvSourceReader.read(config.content());
                yield new SourceData(table.rows(), config.dryRun(), table.columns());
            }
            case JDBC -> {
                MigrationConfigs.JdbcConfig config =
                        read(job.config(), MigrationConfigs.JdbcConfig.class, job.id());
                String password = request == null ? null : request.password();
                if (StringUtils.isBlank(password)) {
                    throw new ValidationException("MIGRATION_JDBC_PASSWORD_REQUIRED",
                            "A password is required to read the JDBC source");
                }
                JdbcSourceSpec spec = new JdbcSourceSpec(config.driverClass(), config.url(),
                        config.username(), config.query());
                yield new SourceData(jdbcSourceReader.read(spec, password), config.dryRun(), null);
            }
        };
    }

    private MigrationViews.JobDetailView store(String name, MigrationSourceType sourceType,
                                               String config, String mapping,
                                               UserInfo currentUser) {
        MigrationJob job = new MigrationJob(WebContext.genId(), currentUser.getInstId(), name,
                sourceType, config, mapping, MigrationJobStatus.PENDING, null,
                currentUser.getUsername(), clock.instant(), null, null);
        repository.insert(job);
        audit("Migration job created: " + name, ConstsAct.CREATE, currentUser);
        return detail(job);
    }

    private MigrationJob requireJob(String id, UserInfo currentUser) {
        MigrationJob job = repository.find(currentUser.getInstId(), id);
        if (job == null) {
            throw new NotFoundException("MIGRATION_JOB_NOT_FOUND",
                    "Migration job was not found: " + id);
        }
        return job;
    }

    private MigrationViews.JobView jobView(MigrationJob job) {
        return new MigrationViews.JobView(job.id(), job.name(), job.sourceType().name(),
                job.status().name(), summary(job), job.createdBy(), job.createdDate(),
                job.startedDate(), job.completedDate());
    }

    private MigrationViews.JobDetailView detail(MigrationJob job) {
        return new MigrationViews.JobDetailView(job.id(), job.name(), job.sourceType().name(),
                job.status().name(), dryRun(job), summary(job), source(job), mappingView(job),
                job.createdBy(), job.createdDate(), job.startedDate(), job.completedDate());
    }

    private MigrationRunSummary summary(MigrationJob job) {
        return job.summary() == null
                ? null
                : read(job.summary(), MigrationRunSummary.class, job.id());
    }

    private boolean dryRun(MigrationJob job) {
        return switch (job.sourceType()) {
            case CSV -> read(job.config(), MigrationConfigs.CsvConfig.class, job.id()).dryRun();
            case JDBC -> read(job.config(), MigrationConfigs.JdbcConfig.class, job.id()).dryRun();
        };
    }

    private MigrationViews.SourceView source(MigrationJob job) {
        return switch (job.sourceType()) {
            case CSV -> {
                MigrationConfigs.CsvConfig config =
                        read(job.config(), MigrationConfigs.CsvConfig.class, job.id());
                yield new MigrationViews.SourceView(config.fileName(), null, null, null, null);
            }
            case JDBC -> {
                MigrationConfigs.JdbcConfig config =
                        read(job.config(), MigrationConfigs.JdbcConfig.class, job.id());
                yield new MigrationViews.SourceView(null, config.driverClass(), config.url(),
                        config.username(), config.query());
            }
        };
    }

    private MigrationViews.MappingView mappingView(MigrationJob job) {
        MigrationMapping mapping = read(job.mapping(), MigrationMapping.class, job.id());
        return new MigrationViews.MappingView(columns(mapping.users()),
                columns(mapping.organizations()), columns(mapping.groups()));
    }

    private static List<MigrationViews.ColumnMapping> columns(Map<String, String> mapping) {
        return mapping.entrySet().stream()
                .map(entry -> new MigrationViews.ColumnMapping(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static void requireColumns(MigrationMapping mapping, Collection<String> columns) {
        List<String> referenced = new ArrayList<>();
        referenced.addAll(mapping.users().values());
        referenced.addAll(mapping.organizations().values());
        referenced.addAll(mapping.groups().values());
        for (String column : referenced) {
            if (!columns.contains(column)) {
                throw new ValidationException("MIGRATION_COLUMN_NOT_FOUND",
                        "A mapped source column is not present in the source: " + column);
            }
        }
    }

    private static void requireRowLimit(int size) {
        if (size > MAX_ROWS) {
            throw new ValidationException("MIGRATION_ROW_LIMIT_EXCEEDED",
                    "A migration may contain at most " + MAX_ROWS + " rows");
        }
    }

    private static String readContent(MultipartFile file) {
        try {
            return new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new ValidationException("MIGRATION_CSV_READ_FAILED",
                    "The CSV file could not be read", exception);
        }
    }

    private void audit(String message, String action, UserInfo currentUser) {
        // The job stores the imported source data, so the audit row records only the message text.
        systemLogs.insert(AUDIT_TOPIC, message, action, ConstsActResult.SUCCESS, currentUser,
                message);
    }

    private static String write(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Failed to serialize migration job data", exception);
        }
    }

    private static <T> T read(String json, Class<T> type, String jobId) {
        try {
            return MAPPER.readValue(json, type);
        } catch (JacksonException exception) {
            throw new IllegalStateException(
                    "Stored migration job data is invalid for job " + jobId, exception);
        }
    }

    private record SourceData(List<MigrationRow> rows, boolean dryRun, List<String> columns) {
    }
}