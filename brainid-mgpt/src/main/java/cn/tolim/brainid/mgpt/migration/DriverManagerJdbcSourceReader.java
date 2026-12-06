package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.support.JdbcUtils;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class DriverManagerJdbcSourceReader implements JdbcSourceReader {

    static final int MAX_ROWS = 50_000;
    private static final int QUERY_TIMEOUT_SECONDS = 60;

    @Override
    public List<MigrationRow> read(JdbcSourceSpec spec, String password) {
        try (Connection connection = connect(spec, password);
             PreparedStatement statement = connection.prepareStatement(spec.query())) {
            statement.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            statement.setMaxRows(MAX_ROWS + 1);
            try (ResultSet resultSet = statement.executeQuery()) {
                return rows(resultSet);
            }
        } catch (SQLException exception) {
            throw new ValidationException("MIGRATION_JDBC_READ_FAILED",
                    "The JDBC source could not be read", exception);
        }
    }

    private static Connection connect(JdbcSourceSpec spec, String password) {
        try {
            return JdbcUtils.connect(spec.url(), spec.username(), password, spec.driverClass());
        } catch (IllegalStateException exception) {
            // The connector message repeats the connection URL, so the failure is translated here.
            throw new ValidationException("MIGRATION_JDBC_CONNECT_FAILED",
                    "The JDBC source could not be reached", exception);
        }
    }

    private static List<MigrationRow> rows(ResultSet resultSet) throws SQLException {
        ResultSetMetaData metaData = resultSet.getMetaData();
        int columnCount = metaData.getColumnCount();
        String[] labels = new String[columnCount];
        for (int column = 1; column <= columnCount; column++) {
            labels[column - 1] = metaData.getColumnLabel(column);
        }
        List<MigrationRow> rows = new ArrayList<>();
        while (resultSet.next()) {
            Map<String, String> values = new HashMap<>();
            for (int column = 1; column <= columnCount; column++) {
                String value = resultSet.getString(column);
                if (value != null) {
                    values.put(labels[column - 1], value);
                }
            }
            rows.add(new MigrationRow(rows.size() + 1, values));
        }
        return rows;
    }
}