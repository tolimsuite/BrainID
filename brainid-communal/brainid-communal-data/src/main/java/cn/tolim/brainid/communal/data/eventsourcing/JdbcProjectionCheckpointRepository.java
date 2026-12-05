package cn.tolim.brainid.communal.data.eventsourcing;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcProjectionCheckpointRepository implements ProjectionCheckpointRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcProjectionCheckpointRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public long position(String projector, String instId) {
        return jdbcTemplate.queryForObject(
                "select coalesce((select position from brainid_projection_checkpoint"
                        + " where projector = ? and instid = ?), 0)",
                Long.class,
                projector,
                instId);
    }

    @Override
    public void save(String projector, String instId, long position) {
        // greatest keeps the checkpoint monotonic so a stale writer cannot replay events twice.
        jdbcTemplate.update("""
                insert into brainid_projection_checkpoint (projector, instid, position, updatedate)
                values (?, ?, ?, CURRENT_TIMESTAMP)
                on conflict (projector, instid) do update
                    set position = greatest(brainid_projection_checkpoint.position, excluded.position),
                        updatedate = CURRENT_TIMESTAMP
                """,
                projector,
                instId,
                position);
    }
}