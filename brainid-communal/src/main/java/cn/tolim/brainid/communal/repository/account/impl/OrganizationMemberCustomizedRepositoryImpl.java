package cn.tolim.brainid.communal.repository.account.impl;

import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberCustomizedRepository;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OrganizationMemberCustomizedRepositoryImpl
    implements OrganizationMemberCustomizedRepository {

  @Override
  public void batchSave(List<OrganizationMemberEntity> list) {
    jdbcTemplate.batchUpdate(
        "INSERT INTO brainid_organization_member (id_, org_id, user_id, create_by, create_time,"
            + " update_by, update_time, remark_, is_deleted) VALUES (?,?,?,?,?,?,?,?,?)",
        new BatchPreparedStatementSetter() {

          @Override
          public void setValues(@NonNull PreparedStatement ps, int i) throws SQLException {
            OrganizationMemberEntity entity = list.get(i);
            ps.setString(1, entity.getId() != null ? entity.getId() : UUID.randomUUID().toString());
            ps.setString(2, entity.getOrgId());
            ps.setString(3, entity.getUserId());
            ps.setString(4, entity.getCreateBy());
            ps.setTimestamp(5, Timestamp.valueOf(entity.getCreateTime()));
            ps.setString(6, entity.getUpdateBy());
            ps.setTimestamp(7, Timestamp.valueOf(entity.getUpdateTime()));
            ps.setString(8, entity.getRemark());
            ps.setBoolean(9, false);
          }

          @Override
          public int getBatchSize() {
            return list.size();
          }
        });
  }

  private final JdbcTemplate jdbcTemplate;
}
