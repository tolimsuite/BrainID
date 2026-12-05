package cn.tolim.brainid.mgpt.sync;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class JdbcSyncWebhookTargetStore implements SyncWebhookTargetStore {

    private static final String COLUMNS = "id, instid, service, status, webhooktoken";

    private final JdbcTemplate jdbcTemplate;

    public JdbcSyncWebhookTargetStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public SyncWebhookTarget find(String instId, String id) {
        return first(jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_synchronizers where instid = ? and id = ?",
                JdbcSyncWebhookTargetStore::mapRow,
                instId,
                id));
    }

    @Override
    public SyncWebhookTarget findById(String id) {
        return first(jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_synchronizers where id = ?",
                JdbcSyncWebhookTargetStore::mapRow,
                id));
    }

    private static SyncWebhookTarget first(List<SyncWebhookTarget> rows) {
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private static SyncWebhookTarget mapRow(ResultSet resultSet, int rowNumber)
            throws SQLException {
        return new SyncWebhookTarget(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("service"),
                resultSet.getString("status"),
                resultSet.getString("webhooktoken"));
    }

    @Override
    public boolean saveTokenDigest(String instId, String id, String tokenDigest) {
        return jdbcTemplate.update(
                "update brainid_synchronizers set webhooktoken = ?,"
                        + " modifieddate = current_timestamp where instid = ? and id = ?",
                tokenDigest, instId, id) > 0;
    }
}