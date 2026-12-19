package cn.tolim.brainid.communal.repository.account.impl;

import static cn.tolim.brainid.communal.constant.AccountConstants.USER_CACHE_NAME;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.communal.entity.account.query.UserListNotInGroupQuery;
import cn.tolim.brainid.communal.entity.account.query.UserListQuery;
import cn.tolim.brainid.communal.repository.account.UserRepositoryCustomized;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@AllArgsConstructor
@CacheConfig(cacheNames = {USER_CACHE_NAME})
public class UserRepositoryCustomizedImpl implements UserRepositoryCustomized {

  @Override
  public Page<UserPO> getUserList(UserListQuery query, Pageable pageable) {

    String listSql =
        getUserListHql(
            """
                NEW cn.tolim.brainid.communal.entity.account.po.UserPO(
                    usr,LISTAGG(organization_.displayPath,','))
            """);
    String countSql = getUserListHql(" COUNT(DISTINCT usr.id) ");
    StringBuilder whereSql = new StringBuilder(" WHERE 1 = 1");
    Map<String, Object> args = new HashMap<>();

    if (StringUtils.isNotBlank(query.getOrganizationId())) {
      if (Boolean.TRUE.equals(query.getInclSubOrganization())) {

        whereSql.append(" AND LOCATE(:orgId, organization_.path) > 0");
        args.put("orgId", query.getOrganizationId());
      } else {
        whereSql.append(" AND organization_.id = :orgId");
        args.put("orgId", query.getOrganizationId());
      }
    }

    if (Objects.nonNull(query.getAllowedOrganizationIds())) {
      if (query.getAllowedOrganizationIds().isEmpty()) {
        whereSql.append(" AND 1 = 0");
      } else {
        whereSql.append(" AND organization_.id IN :allowedOrganizationIds");
        args.put("allowedOrganizationIds", query.getAllowedOrganizationIds());
      }
    }

    if (StringUtils.isNoneBlank(query.getUsername())) {
      whereSql.append(" AND usr.username LIKE :username");
      args.put("username", "%" + query.getUsername() + "%");
    }

    if (StringUtils.isNoneBlank(query.getFullName())) {
      whereSql.append(" AND usr.fullName LIKE :fullName");
      args.put("fullName", "%" + query.getFullName() + "%");
    }

    if (StringUtils.isNoneBlank(query.getKeyword())) {
      whereSql.append(
          " AND (usr.username LIKE :keyword OR usr.fullName LIKE :keyword"
              + " OR usr.phone LIKE :keyword OR usr.email LIKE :keyword)");
      args.put("keyword", "%" + query.getKeyword() + "%");
    }

    if (StringUtils.isNoneBlank(query.getPhone())) {
      whereSql.append(" AND usr.phone = :phone");
      args.put("phone", query.getPhone());
    }

    if (StringUtils.isNoneBlank(query.getEmail())) {
      whereSql.append(" AND usr.email LIKE :email");
      args.put("email", "%" + query.getEmail() + "%");
    }

    if (Objects.nonNull(query.getStatus())) {
      whereSql.append(" AND usr.status = :status");
      args.put("status", query.getStatus());
    }

    if (Objects.nonNull(query.getDataOrigin())) {
      whereSql.append(" AND usr.dataOrigin = :dataOrigin");
      args.put("dataOrigin", query.getDataOrigin());
    }

    if (!Boolean.TRUE.equals(query.getIncludeAdministrator())) {
      whereSql.append(" AND usr.userType <> :excludedUserType");
      args.put("excludedUserType", UserType.ADMIN);
    }

    TypedQuery<UserPO> listQuery =
        buildUserListQuery(listSql + whereSql + " GROUP BY usr.id ", args, pageable);
    TypedQuery<Long> countQuery = buildCountQuery(countSql + whereSql, args);
    return new PageImpl<>(listQuery.getResultList(), pageable, countQuery.getSingleResult());
  }

  @Override
  public Page<UserPO> getUserListNotInGroupId(UserListNotInGroupQuery query, Pageable pageable) {

    String listSql =
        getUserListHql(
            """
                NEW cn.tolim.brainid.communal.entity.account.po.UserPO(
                    usr,LISTAGG(organization_.displayPath,','))
            """);
    String countSql = getUserListHql(" COUNT(DISTINCT usr.id) ");
    Map<String, Object> args = new HashMap<>();
    StringBuilder whereSql =
        new StringBuilder(
            """
            WHERE NOT EXISTS (
                 SELECT 1
                 FROM UserGroupMemberEntity ugm
                 WHERE ugm.userId = usr.id
                 AND ugm.groupId = :userGroupId
             )
            """);
    args.put("userGroupId", query.getId());
    if (StringUtils.isNoneBlank(query.getKeyword())) {
      whereSql.append(" AND ( usr.username LIKE :keyWord");
      whereSql.append(" OR  usr.fullName LIKE :keyWord");
      whereSql.append(" OR  usr.phone LIKE :keyWord");
      whereSql.append(" OR  usr.email LIKE :keyWord )");
      args.put("keyWord", "%" + query.getKeyword() + "%");
    }
    TypedQuery<UserPO> listQuery =
        buildUserListQuery(listSql + whereSql + " GROUP BY usr.id ", args, pageable);
    TypedQuery<Long> countQuery = buildCountQuery(countSql + whereSql, args);
    return new PageImpl<>(listQuery.getResultList(), pageable, countQuery.getSingleResult());
  }

  @NonNull
  private static String getUserListHql(String columns) {
    return """
    SELECT
        %s
    FROM
        UserEntity usr
        LEFT JOIN OrganizationMemberEntity om ON usr.id = om.userId
        LEFT JOIN OrganizationEntity organization_ ON organization_.id = om.orgId
    """
        .formatted(columns);
  }

  private TypedQuery<UserPO> buildUserListQuery(
      String sql, Map<String, Object> args, Pageable pageable) {
    TypedQuery<UserPO> query = entityManager.createQuery(sql, UserPO.class);
    args.forEach(query::setParameter);
    query.setFirstResult((int) pageable.getOffset());
    query.setMaxResults(pageable.getPageSize());
    return query;
  }

  private TypedQuery<Long> buildCountQuery(String countSql, Map<String, Object> args) {
    TypedQuery<Long> query = entityManager.createQuery(countSql, Long.class);
    args.forEach(query::setParameter);
    return query;
  }

  @Override
  public List<UserEntity> findAllByOrgIdNotExistAndIdentitySourceId(String identitySourceId) {
    return entityManager
        .createQuery(
            """
            SELECT
                usr
            FROM
                UserEntity usr
                LEFT JOIN OrganizationMemberEntity organization_member ON usr.id = organization_member.userId
            WHERE
                organization_member.userId IS NULL AND usr.identitySourceId = :identitySourceId
            """,
            UserEntity.class)
        .setParameter("identitySourceId", identitySourceId)
        .getResultList();
  }

  @Override
  @CacheEvict(allEntries = true)
  public void batchSave(List<UserEntity> list) {

    jdbcTemplate.batchUpdate(
        "INSERT INTO brainid_user (id_, username_, password_, email_, phone_, phone_area_code,"
            + " full_name,nick_name, avatar_, external_id, expire_date, status_, email_verified,"
            + " phone_verified,"
            + " auth_total,last_auth_ip,last_auth_time,expand_,data_origin,identity_source_id,last_update_password_time"
            + " ,create_by,create_time,update_by,update_time,remark_,is_deleted) values"
            + " (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ",
        new BatchPreparedStatementSetter() {

          @Override
          public void setValues(@NonNull PreparedStatement ps, int i) throws SQLException {
            UserEntity entity = list.get(i);
            ps.setString(1, entity.getId());
            ps.setString(2, entity.getUsername());
            ps.setString(3, entity.getPassword());
            ps.setObject(4, StringUtils.isBlank(entity.getEmail()) ? null : entity.getEmail());
            ps.setObject(5, StringUtils.isBlank(entity.getPhone()) ? null : entity.getPhone());
            ps.setString(6, entity.getPhoneAreaCode());
            ps.setString(7, entity.getFullName());
            ps.setString(8, entity.getNickName());
            ps.setString(9, entity.getAvatar());
            ps.setString(10, entity.getExternalId());
            ps.setDate(
                11,
                Objects.isNull(entity.getExpireDate())
                    ? null
                    : Date.valueOf(entity.getExpireDate()));
            ps.setString(12, entity.getStatus().getCode());
            ps.setBoolean(
                13, !Objects.isNull(entity.getEmailVerified()) && entity.getEmailVerified());
            ps.setBoolean(
                14, !Objects.isNull(entity.getPhoneVerified()) && entity.getPhoneVerified());
            ps.setLong(15, Objects.isNull(entity.getAuthTotal()) ? 0L : entity.getAuthTotal());
            ps.setString(16, entity.getLastAuthIp());
            ps.setTimestamp(
                17,
                !Objects.isNull(entity.getLastAuthTime())
                    ? Timestamp.valueOf(entity.getLastAuthTime())
                    : null);
            ps.setString(18, entity.getExpand());
            ps.setString(19, entity.getDataOrigin());
            ps.setObject(20, entity.getIdentitySourceId());
            ps.setTimestamp(
                21,
                !Objects.isNull(entity.getLastUpdatePasswordTime())
                    ? Timestamp.valueOf(entity.getLastUpdatePasswordTime())
                    : null);
            ps.setString(22, entity.getCreateBy());
            ps.setTimestamp(23, Timestamp.valueOf(entity.getCreateTime()));
            ps.setString(24, entity.getUpdateBy());
            ps.setTimestamp(25, Timestamp.valueOf(entity.getUpdateTime()));
            ps.setString(26, entity.getRemark());
            ps.setBoolean(27, false);
          }

          @Override
          public int getBatchSize() {
            return list.size();
          }
        });
  }

  @Override
  @CacheEvict(allEntries = true)
  public void batchUpdate(List<UserEntity> list) {

    jdbcTemplate.batchUpdate(
        "UPDATE brainid_user SET username_=?, password_=?, email_=?, phone_=?,"
            + " phone_area_code=?,full_name=?,nick_name=?, avatar_=?, external_id=?, expire_date=?,"
            + " status_=?, email_verified=?, phone_verified=?,"
            + " auth_total=?,last_auth_ip=?,last_auth_time=?,expand_=?,data_origin=?,identity_source_id=?,last_update_password_time"
            + " =?,create_by=?,create_time=?,update_by=?,update_time=?,remark_=? WHERE  id_=?",
        new BatchPreparedStatementSetter() {

          @Override
          public void setValues(@NonNull PreparedStatement ps, int i) throws SQLException {
            UserEntity entity = list.get(i);
            ps.setString(1, entity.getUsername());
            ps.setString(2, entity.getPassword());
            ps.setObject(3, StringUtils.isBlank(entity.getEmail()) ? null : entity.getEmail());
            ps.setObject(4, StringUtils.isBlank(entity.getPhone()) ? null : entity.getPhone());
            ps.setString(5, entity.getPhoneAreaCode());
            ps.setString(6, entity.getFullName());
            ps.setString(7, entity.getNickName());
            ps.setString(8, entity.getAvatar());
            ps.setString(9, entity.getExternalId());
            ps.setDate(
                10,
                Objects.isNull(entity.getExpireDate())
                    ? null
                    : Date.valueOf(entity.getExpireDate()));
            ps.setString(11, entity.getStatus().getCode());
            ps.setBoolean(
                12, !Objects.isNull(entity.getEmailVerified()) && entity.getEmailVerified());
            ps.setBoolean(
                13, !Objects.isNull(entity.getPhoneVerified()) && entity.getPhoneVerified());
            ps.setLong(14, entity.getAuthTotal());
            ps.setString(15, entity.getLastAuthIp());
            ps.setTimestamp(
                16,
                !Objects.isNull(entity.getLastAuthTime())
                    ? Timestamp.valueOf(entity.getLastAuthTime())
                    : null);
            ps.setString(17, entity.getExpand());
            ps.setString(18, entity.getDataOrigin());
            ps.setObject(19, entity.getIdentitySourceId());
            ps.setTimestamp(
                20,
                !Objects.isNull(entity.getLastUpdatePasswordTime())
                    ? Timestamp.valueOf(entity.getLastUpdatePasswordTime())
                    : null);
            ps.setString(21, entity.getCreateBy());
            ps.setTimestamp(22, Timestamp.valueOf(entity.getCreateTime()));
            ps.setString(23, entity.getUpdateBy());
            ps.setTimestamp(24, Timestamp.valueOf(entity.getUpdateTime()));
            ps.setString(25, entity.getRemark());
            ps.setString(26, entity.getId());
          }

          @Override
          public int getBatchSize() {
            return list.size();
          }
        });
  }

  private final JdbcTemplate jdbcTemplate;

  private final EntityManager entityManager;
}
