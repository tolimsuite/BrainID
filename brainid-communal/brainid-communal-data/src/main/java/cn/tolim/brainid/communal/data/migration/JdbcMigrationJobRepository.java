package cn.tolim.brainid.communal.data.migration;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcMigrationJobRepository implements MigrationJobRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS = "id, instid, name, source_type, config, mapping, status,"
            + " summary, createdby, createddate, starteddate, completeddate";

    private static final String INSERT_JOB = """
            insert into brainid_migration_jobs
                (id, instid, name, source_type, config, mapping, status, summary, createdby,
                 createddate, starteddate, completeddate)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String MARK_RUNNING = """
            update brainid_migration_jobs
               set status = 'RUNNING', summary = null, starteddate = ?, completeddate = null
             where instid = ? and id = ? and status = 'PENDING'
            """;

    private static final String RESTART = """
            update brainid_migration_jobs
               set status = 'RUNNING', summary = null, starteddate = ?, completeddate = null
             where instid = ? and id = ? and status = 'FAILED'
            """;

    private static final String FINISH = """
            update brainid_migration_jobs
               set status = ?, summary = ?, completeddate = ?
             where instid = ? and id = ? and status = 'RUNNING'
            """;

    private static final String CANCEL = """
            update brainid_migration_jobs
               set status = 'FAILED', summary = ?, completeddate = ?
             where instid = ? and id = ? and status in ('PENDING', 'RUNNING')
            """;

    private static final String DELETE = """
            delete from brainid_migration_jobs
             where instid = ? and id = ? and status in ('COMPLETED', 'FAILED')
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcMigrationJobRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<MigrationJob> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_migration_jobs where instid = ?"
                        + " order by createddate desc, id limit ? offset ?",
                jobMapper(), instId, limit, offset);
    }

    @Override
    public long count(String instId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_migration_jobs where instid = ?", Long.class, instId);
        return count == null ? 0L : count;
    }

    @Override
    public MigrationJob find(String instId, String id) {
        List<MigrationJob> jobs = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_migration_jobs where instid = ? and id = ?",
                jobMapper(), instId, id);
        return jobs.isEmpty() ? null : jobs.getFirst();
    }

    @Override
    public void insert(MigrationJob job) {
        String id = job.id() == null || job.id().isBlank()
                ? ID_GENERATOR.generate() : job.id();
        Instant createdDate = job.createdDate() == null ? Instant.now() : job.createdDate();
        jdbcTemplate.update(INSERT_JOB,
                id,
                job.instId(),
                job.name(),
                job.sourceType().name(),
                job.config(),
                job.mapping(),
                job.status().name(),
                job.summary(),
                job.createdBy(),
                Timestamp.from(createdDate),
                timestamp(job.startedDate()),
                timestamp(job.completedDate()));
    }

    @Override
    public boolean markRunning(String instId, String id, Instant startedDate) {
        return jdbcTemplate.update(MARK_RUNNING, Timestamp.from(startedDate), instId, id) > 0;
    }

    @Override
    public boolean restart(String instId, String id, Instant startedDate) {
        return jdbcTemplate.update(RESTART, Timestamp.from(startedDate), instId, id) > 0;
    }

    @Override
    public boolean finish(String instId, String id, MigrationJobStatus status, String summary,
                          Instant completedDate) {
        return jdbcTemplate.update(FINISH, status.name(), summary, Timestamp.from(completedDate),
                instId, id) > 0;
    }

    @Override
    public boolean cancel(String instId, String id, String summary, Instant completedDate) {
        return jdbcTemplate.update(CANCEL, summary, Timestamp.from(completedDate), instId, id) > 0;
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(DELETE, instId, id) > 0;
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static RowMapper<MigrationJob> jobMapper() {
        return JdbcMigrationJobRepository::mapJob;
    }

    private static MigrationJob mapJob(ResultSet resultSet, int rowNumber) throws SQLException {
        return new MigrationJob(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                MigrationSourceType.valueOf(resultSet.getString("source_type")),
                resultSet.getString("config"),
                resultSet.getString("mapping"),
                MigrationJobStatus.valueOf(resultSet.getString("status")),
                resultSet.getString("summary"),
                resultSet.getString("createdby"),
                instant(resultSet.getTimestamp("createddate")),
                instant(resultSet.getTimestamp("starteddate")),
                instant(resultSet.getTimestamp("completeddate")));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}