package cn.tolim.brainid.audit.repository.impl.mapper;

import cn.tolim.brainid.audit.repository.result.AuthnQuantityResult;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.jspecify.annotations.NonNull;
import org.springframework.jdbc.core.RowMapper;

@SuppressWarnings("DuplicatedCode")
public class AuthnQuantityResultMapper implements RowMapper<AuthnQuantityResult> {

  @Override
  public AuthnQuantityResult mapRow(@NonNull ResultSet rs, int rowNum) throws SQLException {

    AuthnQuantityResult user = new AuthnQuantityResult();
    user.setName(rs.getString("name_"));
    user.setCount(rs.getLong("count_"));
    user.setStatus(rs.getString("status_"));

    return user;
  }
}
