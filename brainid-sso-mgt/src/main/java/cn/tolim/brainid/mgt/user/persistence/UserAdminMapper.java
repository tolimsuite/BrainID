package cn.tolim.brainid.mgt.user.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserAdminMapper {

    @Select("""
            <script>
            WITH RECURSIVE organization_tree AS (
              SELECT id FROM brainid_organizations WHERE id = #{organizationId}
              UNION ALL
              SELECT child.id FROM brainid_organizations child
              JOIN organization_tree parent ON child.parent_id = parent.id
            )
            SELECT a.id AS id,
                   a.login_name AS login_name,
                   a.display_name AS display_name,
                   a.status AS status,
                   a.source AS source,
                   a.created_at AS created_at,
                   (SELECT b.external_id FROM brainid_identity_bindings b
                     WHERE b.account_id = a.id AND b.provider = 'sms' AND b.deleted = false
                     ORDER BY b.updated_at DESC LIMIT 1) AS phone,
                   (SELECT b.external_id FROM brainid_identity_bindings b
                     WHERE b.account_id = a.id AND b.provider = 'email' AND b.deleted = false
                     ORDER BY b.updated_at DESC LIMIT 1) AS email,
                   (SELECT count(*) FROM brainid_audit_events e
                     WHERE e.event_code = 'LOGIN_SUCCEEDED' AND e.target_type = 'account'
                       AND e.target_id = a.id::text) AS login_count,
                   (SELECT max(e.occurred_at) FROM brainid_audit_events e
                     WHERE e.event_code = 'LOGIN_SUCCEEDED' AND e.target_type = 'account'
                       AND e.target_id = a.id::text) AS last_login_at
            FROM brainid_accounts a
            WHERE 1 = 1
            <if test="deleted != null"> AND a.deleted = #{deleted} </if>
            <if test="id != null"> AND a.id = #{id} </if>
            <if test="name != null">
              AND (lower(a.display_name) LIKE lower(concat('%', #{name}, '%'))
                   OR lower(a.login_name) LIKE lower(concat('%', #{name}, '%')))
            </if>
            <if test="phone != null">
              AND EXISTS (SELECT 1 FROM brainid_identity_bindings b
                          WHERE b.account_id = a.id AND b.provider = 'sms' AND b.deleted = false
                            AND b.external_id LIKE concat('%', #{phone}, '%'))
            </if>
            <if test="email != null">
              AND EXISTS (SELECT 1 FROM brainid_identity_bindings b
                          WHERE b.account_id = a.id AND b.provider = 'email' AND b.deleted = false
                            AND b.external_id LIKE concat('%', #{email}, '%'))
            </if>
            <if test="status != null"> AND a.status = #{status} </if>
            <if test="source != null"> AND a.source = #{source} </if>
            <if test="unassigned">
              AND NOT EXISTS (SELECT 1 FROM brainid_organization_members m WHERE m.account_id = a.id)
            </if>
            <if test="organizationId != null">
              AND EXISTS (
                SELECT 1 FROM brainid_organization_members m
                WHERE m.account_id = a.id AND m.organization_id IN (
                  <choose>
                    <when test="includeDescendants">SELECT id FROM organization_tree</when>
                    <otherwise>#{organizationId}</otherwise>
                  </choose>
                )
              )
            </if>
            ORDER BY
            <choose>
              <when test="sort == 'recent_login'"> last_login_at DESC NULLS LAST, a.id DESC </when>
              <when test="sort == 'login_count'"> login_count DESC, a.id DESC </when>
              <otherwise> a.created_at DESC, a.id DESC </otherwise>
            </choose>
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "id", javaType = Long.class),
            @Arg(column = "login_name", javaType = String.class),
            @Arg(column = "display_name", javaType = String.class),
            @Arg(column = "status", javaType = String.class),
            @Arg(column = "source", javaType = String.class),
            @Arg(column = "created_at", javaType = Instant.class),
            @Arg(column = "phone", javaType = String.class),
            @Arg(column = "email", javaType = String.class),
            @Arg(column = "login_count", javaType = Long.class),
            @Arg(column = "last_login_at", javaType = Instant.class)
    })
    List<UserAccountRow> searchUsers(
            @Param("id") Long id,
            @Param("name") String name,
            @Param("phone") String phone,
            @Param("email") String email,
            @Param("status") String status,
            @Param("source") String source,
            @Param("organizationId") Long organizationId,
            @Param("includeDescendants") boolean includeDescendants,
            @Param("unassigned") boolean unassigned,
            @Param("deleted") Boolean deleted,
            @Param("sort") String sort,
            @Param("limit") int limit,
            @Param("offset") int offset);

    @Select("""
            <script>
            WITH RECURSIVE organization_tree AS (
              SELECT id FROM brainid_organizations WHERE id = #{organizationId}
              UNION ALL
              SELECT child.id FROM brainid_organizations child
              JOIN organization_tree parent ON child.parent_id = parent.id
            )
            SELECT count(*)
            FROM brainid_accounts a
            WHERE 1 = 1
            <if test="deleted != null"> AND a.deleted = #{deleted} </if>
            <if test="id != null"> AND a.id = #{id} </if>
            <if test="name != null">
              AND (lower(a.display_name) LIKE lower(concat('%', #{name}, '%'))
                   OR lower(a.login_name) LIKE lower(concat('%', #{name}, '%')))
            </if>
            <if test="phone != null">
              AND EXISTS (SELECT 1 FROM brainid_identity_bindings b
                          WHERE b.account_id = a.id AND b.provider = 'sms' AND b.deleted = false
                            AND b.external_id LIKE concat('%', #{phone}, '%'))
            </if>
            <if test="email != null">
              AND EXISTS (SELECT 1 FROM brainid_identity_bindings b
                          WHERE b.account_id = a.id AND b.provider = 'email' AND b.deleted = false
                            AND b.external_id LIKE concat('%', #{email}, '%'))
            </if>
            <if test="status != null"> AND a.status = #{status} </if>
            <if test="source != null"> AND a.source = #{source} </if>
            <if test="unassigned">
              AND NOT EXISTS (SELECT 1 FROM brainid_organization_members m WHERE m.account_id = a.id)
            </if>
            <if test="organizationId != null">
              AND EXISTS (
                SELECT 1 FROM brainid_organization_members m
                WHERE m.account_id = a.id AND m.organization_id IN (
                  <choose>
                    <when test="includeDescendants">SELECT id FROM organization_tree</when>
                    <otherwise>#{organizationId}</otherwise>
                  </choose>
                )
              )
            </if>
            </script>
            """)
    long countUsers(
            @Param("id") Long id,
            @Param("name") String name,
            @Param("phone") String phone,
            @Param("email") String email,
            @Param("status") String status,
            @Param("source") String source,
            @Param("organizationId") Long organizationId,
            @Param("includeDescendants") boolean includeDescendants,
            @Param("unassigned") boolean unassigned,
            @Param("deleted") Boolean deleted);

    @Select("""
            <script>
            SELECT m.account_id, m.organization_id
            FROM brainid_organization_members m
            WHERE m.account_id IN
            <foreach collection="accountIds" item="accountId" open="(" separator="," close=")">
              #{accountId}
            </foreach>
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "account_id", javaType = Long.class),
            @Arg(column = "organization_id", javaType = Long.class)
    })
    List<UserOrganizationRow> findUserOrganizations(@Param("accountIds") Collection<Long> accountIds);

    @Select("""
            SELECT provider, external_id
            FROM brainid_identity_bindings
            WHERE account_id = #{accountId} AND deleted = false
            ORDER BY provider
            """)
    @ConstructorArgs({
            @Arg(column = "provider", javaType = String.class),
            @Arg(column = "external_id", javaType = String.class)
    })
    List<UserBindingRow> findBindings(@Param("accountId") long accountId);

    @Select("""
            SELECT occurred_at, event_code, details->>'method' AS method,
                   details->>'channel' AS channel, details->>'provider' AS provider
            FROM brainid_audit_events
            WHERE target_type = 'account' AND target_id = #{accountId}::text
              AND event_code IN ('LOGIN_SUCCEEDED', 'LOGIN_FAILED')
            ORDER BY occurred_at DESC
            LIMIT #{limit}
            """)
    @ConstructorArgs({
            @Arg(column = "occurred_at", javaType = Instant.class),
            @Arg(column = "event_code", javaType = String.class),
            @Arg(column = "method", javaType = String.class),
            @Arg(column = "channel", javaType = String.class),
            @Arg(column = "provider", javaType = String.class)
    })
    List<UserLoginRow> findLoginRecords(@Param("accountId") long accountId, @Param("limit") int limit);

    @Update("""
            UPDATE brainid_accounts
            SET deleted = true, status = 'disabled', updated_at = now()
            WHERE id = #{id} AND deleted = false
            """)
    int markDeleted(@Param("id") long id);

    @Select("SELECT id FROM brainid_accounts WHERE deleted = false")
    List<Long> findActiveAccountIds();

    @Update("""
            UPDATE brainid_accounts
            SET deleted = false, status = 'active', updated_at = now()
            WHERE id = #{id} AND deleted = true
            """)
    int restoreDeleted(@Param("id") long id);

    @Delete("DELETE FROM brainid_accounts WHERE id = #{id} AND deleted = true")
    int purgeDeleted(@Param("id") long id);

    record UserAccountRow(
            Long id,
            String loginName,
            String displayName,
            String status,
            String source,
            Instant createdAt,
            String phone,
            String email,
            Long loginCount,
            Instant lastLoginAt) {
    }

    record UserOrganizationRow(Long accountId, Long organizationId) {
    }

    record UserBindingRow(String provider, String externalId) {
    }

    record UserLoginRow(
            Instant occurredAt,
            String eventCode,
            String method,
            String channel,
            String provider) {
    }
}