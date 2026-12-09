package cn.tolim.brainid.mgt.openplatform.persistence;

import java.time.Instant;
import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AuthorizationAdminMapper {

    @Select("""
            <script>
            SELECT a.id AS id,
                   c.id AS application_id,
                   c.client_id AS client_code,
                   c.name AS application_name,
                   a.principal_name AS principal_name,
                   acc.display_name AS principal_display_name,
                   a.authorization_grant_type AS authorization_grant_type,
                   a.authorized_scopes AS authorized_scopes,
                   a.access_token_type AS access_token_type,
                   a.access_token_issued_at AS access_token_issued_at,
                   a.access_token_expires_at AS access_token_expires_at,
                   a.refresh_token_expires_at AS refresh_token_expires_at,
                   a.authorization_code_issued_at AS authorization_code_issued_at
            FROM oauth2_authorization a
            LEFT JOIN brainid_clients c ON c.id::text = a.registered_client_id
            LEFT JOIN brainid_accounts acc ON acc.id::text = a.principal_name AND acc.deleted = false
            WHERE 1 = 1
            <if test="applicationId != null">AND a.registered_client_id = #{applicationId}</if>
            <if test="keyword != null">
              AND (a.principal_name ILIKE #{keyword}
                OR c.name ILIKE #{keyword}
                OR c.client_id ILIKE #{keyword}
                OR acc.display_name ILIKE #{keyword})
            </if>
            <if test="grantType != null">AND a.authorization_grant_type = #{grantType}</if>
            <if test="from != null">AND COALESCE(a.access_token_issued_at, a.authorization_code_issued_at) &gt;= #{from}</if>
            <if test="to != null">AND COALESCE(a.access_token_issued_at, a.authorization_code_issued_at) &lt;= #{to}</if>
            ORDER BY COALESCE(a.access_token_issued_at, a.authorization_code_issued_at) DESC NULLS LAST, a.id
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<AuthorizationRow> search(
            @Param("applicationId") String applicationId,
            @Param("keyword") String keyword,
            @Param("grantType") String grantType,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("limit") int limit,
            @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM oauth2_authorization a
            LEFT JOIN brainid_clients c ON c.id::text = a.registered_client_id
            LEFT JOIN brainid_accounts acc ON acc.id::text = a.principal_name AND acc.deleted = false
            WHERE 1 = 1
            <if test="applicationId != null">AND a.registered_client_id = #{applicationId}</if>
            <if test="keyword != null">
              AND (a.principal_name ILIKE #{keyword}
                OR c.name ILIKE #{keyword}
                OR c.client_id ILIKE #{keyword}
                OR acc.display_name ILIKE #{keyword})
            </if>
            <if test="grantType != null">AND a.authorization_grant_type = #{grantType}</if>
            <if test="from != null">AND COALESCE(a.access_token_issued_at, a.authorization_code_issued_at) &gt;= #{from}</if>
            <if test="to != null">AND COALESCE(a.access_token_issued_at, a.authorization_code_issued_at) &lt;= #{to}</if>
            </script>
            """)
    long count(
            @Param("applicationId") String applicationId,
            @Param("keyword") String keyword,
            @Param("grantType") String grantType,
            @Param("from") Instant from,
            @Param("to") Instant to);

    @Delete("""
            <script>
            DELETE FROM oauth2_authorization WHERE id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    int deleteByIds(@Param("ids") List<String> ids);
}