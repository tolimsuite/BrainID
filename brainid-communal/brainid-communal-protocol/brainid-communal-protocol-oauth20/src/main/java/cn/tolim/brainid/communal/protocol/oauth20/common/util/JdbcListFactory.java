package cn.tolim.brainid.communal.protocol.oauth20.common.util;

import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.Map;

public interface JdbcListFactory {

    <T> List<T> getList(String sql, Map<String, Object> parameters, RowMapper<T> rowMapper);

}
