package cn.tolim.brainid.audit.repository.impl.mapper;

import cn.tolim.brainid.audit.repository.result.AuditStatisticsResult;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.jdbc.core.RowMapper;

@SuppressWarnings("DuplicatedCode")
public class AuditStatisticsResultMapper implements RowMapper<AuditStatisticsResult> {

  @Override
  public AuditStatisticsResult mapRow(@NonNull ResultSet rs, int rowNum) throws SQLException {

    AuditStatisticsResult user = new AuditStatisticsResult();
    if (StringUtils.isNoneBlank(rs.getString("key_"))) {
      user.setKey(rs.getString("key_").replace("\"", ""));
    }
    user.setCount(rs.getLong("count_"));

    return user;
  }
}
