package cn.tolim.brainid.communal.data.idm.userops;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@Repository
public class JdbcUserExportRepository implements UserExportRepository {

    private static final int FETCH_SIZE = 500;

    private final JdbcTemplate jdbcTemplate;

    public JdbcUserExportRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void stream(UserExportCriteria criteria, List<UserExportColumn> columns,
                       Consumer<String[]> rowConsumer) {
        List<Object> arguments = new ArrayList<>();
        String sql = select(columns) + " from brainid_userinfo u where u.instid = ?"
                + " and u.status <> " + ConstsStatus.DELETE + filters(criteria, arguments)
                + " order by u.id";
        RowCallbackHandler handler =
                resultSet -> rowConsumer.accept(row(resultSet, columns));
        jdbcTemplate.query(
                connection -> preparedStatement(connection, sql, arguments),
                handler);
    }

    private static String select(List<UserExportColumn> columns) {
        return "select " + columns.stream()
                .map(column -> "u." + column.sqlColumn())
                .collect(Collectors.joining(", "));
    }

    private static String filters(UserExportCriteria criteria, List<Object> arguments) {
        StringBuilder sql = new StringBuilder();
        appendEquals(sql, arguments, "u.id", criteria.id());
        appendEquals(sql, arguments, "u.username", criteria.username());
        appendEquals(sql, arguments, "u.employeenumber", criteria.employeeNumber());
        appendEquals(sql, arguments, "u.usertype", criteria.userType());
        appendEquals(sql, arguments, "u.departmentid", criteria.departmentId());
        appendEquals(sql, arguments, "u.email", criteria.email());
        appendEquals(sql, arguments, "u.mobile", criteria.mobile());
        if (criteria.displayName() != null && !criteria.displayName().isBlank()) {
            sql.append(" and u.displayname like ?");
            arguments.add("%" + criteria.displayName().trim() + "%");
        }
        if (criteria.orgId() != null && !criteria.orgId().isBlank()) {
            appendEquals(sql, arguments, "u.orgid", criteria.orgId());
        }
        if (criteria.status() != null) {
            sql.append(" and u.status = ?");
            arguments.add(criteria.status());
        }
        if (criteria.tagId() != null && !criteria.tagId().isBlank()) {
            sql.append(" and exists (select 1 from brainid_user_tag_assign a"
                    + " where a.userid = u.id and a.tagid = ? and a.instid = u.instid)");
            arguments.add(criteria.tagId());
        }
        if (criteria.orgIds() != null) {
            sql.append(" and u.orgid in (")
                    .append(criteria.orgIds().stream().map(id -> "?").collect(Collectors.joining(", ")))
                    .append(")");
            arguments.addAll(criteria.orgIds());
        }
        return sql.toString();
    }

    private static void appendEquals(StringBuilder sql, List<Object> arguments,
                                     String column, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        sql.append(" and ").append(column).append(" = ?");
        arguments.add(value.trim());
    }

    private static PreparedStatement preparedStatement(Connection connection, String sql,
                                                       List<Object> arguments) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        statement.setFetchSize(FETCH_SIZE);
        for (int index = 0; index < arguments.size(); index++) {
            statement.setObject(index + 1, arguments.get(index));
        }
        return statement;
    }

    private static String[] row(ResultSet resultSet, List<UserExportColumn> columns)
            throws SQLException {
        String[] values = new String[columns.size()];
        for (int index = 0; index < values.length; index++) {
            values[index] = value(resultSet, columns.get(index));
        }
        return values;
    }

    private static String value(ResultSet resultSet, UserExportColumn column) throws SQLException {
        if (column == UserExportColumn.STATUS) {
            return String.valueOf(resultSet.getInt(column.sqlColumn()));
        }
        if (column == UserExportColumn.CREATED_DATE
                || column == UserExportColumn.LAST_LOGIN_TIME) {
            Timestamp timestamp = resultSet.getTimestamp(column.sqlColumn());
            return timestamp == null ? "" : timestamp.toInstant().toString();
        }
        String value = resultSet.getString(column.sqlColumn());
        return value == null ? "" : value;
    }
}