package cn.tolim.brainid.communal.protocol.oauth20.common.util;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import java.util.List;
import java.util.Map;

public class DefaultJdbcListFactory implements JdbcListFactory {

    private final NamedParameterJdbcOperations jdbcTemplate;

    public DefaultJdbcListFactory(NamedParameterJdbcOperations jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public <T> List<T> getList(String sql, Map<String, Object> parameters, RowMapper<T> rowMapper) {
        return jdbcTemplate.query(sql, parameters, rowMapper);
    }

}
