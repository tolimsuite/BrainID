package cn.tolim.brainid.mgt.integration.records.persistence;

import java.time.Instant;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface IntegrationRecordsMapper {

    @Select("""
            <script>
            SELECT b.id AS id,
                   b.account_id AS account_id,
                   a.login_name AS login_name,
                   a.display_name AS display_name,
                   b.provider AS provider,
                   b.external_id AS external_id,
                   b.created_at AS created_at,
                   b.updated_at AS updated_at
            FROM brainid_identity_bindings b
            LEFT JOIN brainid_accounts a ON a.id = b.account_id
            WHERE 1 = 1
            <if test="provider != null">AND b.provider = #{provider}</if>
            <if test="keyword != null">
              AND (a.login_name ILIKE #{keyword} OR a.display_name ILIKE #{keyword}
                OR b.external_id ILIKE #{keyword})
            </if>
            <if test="from != null">AND b.created_at &gt;= #{from}</if>
            <if test="to != null">AND b.created_at &lt;= #{to}</if>
            ORDER BY b.created_at DESC, b.id DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<BindingRow> findBindings(
            @Param("provider") String provider,
            @Param("keyword") String keyword,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("limit") int limit,
            @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM brainid_identity_bindings b
            LEFT JOIN brainid_accounts a ON a.id = b.account_id
            WHERE 1 = 1
            <if test="provider != null">AND b.provider = #{provider}</if>
            <if test="keyword != null">
              AND (a.login_name ILIKE #{keyword} OR a.display_name ILIKE #{keyword}
                OR b.external_id ILIKE #{keyword})
            </if>
            <if test="from != null">AND b.created_at &gt;= #{from}</if>
            <if test="to != null">AND b.created_at &lt;= #{to}</if>
            </script>
            """)
    long countBindings(
            @Param("provider") String provider,
            @Param("keyword") String keyword,
            @Param("from") Instant from,
            @Param("to") Instant to);

    @Select("""
            <script>
            SELECT e.id AS id,
                   e.occurred_at AS occurred_at,
                   e.target_type AS target_type,
                   e.target_id AS target_id,
                   e.outcome AS outcome,
                   a.display_name AS display_name,
                   a.login_name AS login_name,
                   e.details->>'provider' AS provider,
                   e.details->>'reason' AS reason,
                   e.details->>'ip' AS client_ip
            FROM brainid_audit_events e
            LEFT JOIN brainid_accounts a
              ON e.target_type = 'account' AND a.id::text = e.target_id
            WHERE e.event_code IN ('LOGIN_SUCCEEDED', 'LOGIN_FAILED')
              AND e.details->>'method' = 'external'
            <if test="provider != null">AND e.details->>'provider' = #{provider}</if>
            <if test="outcome != null">AND e.outcome = #{outcome}</if>
            <if test="from != null">AND e.occurred_at &gt;= #{from}</if>
            <if test="to != null">AND e.occurred_at &lt;= #{to}</if>
            <if test="keyword != null">
              AND (a.display_name ILIKE #{keyword} OR a.login_name ILIKE #{keyword}
                OR e.target_id ILIKE #{keyword} OR e.details::text ILIKE #{keyword})
            </if>
            ORDER BY e.occurred_at DESC, e.id DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<ExternalAuthorizationRow> findAuthorizations(
            @Param("provider") String provider,
            @Param("outcome") String outcome,
            @Param("keyword") String keyword,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("limit") int limit,
            @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM brainid_audit_events e
            LEFT JOIN brainid_accounts a
              ON e.target_type = 'account' AND a.id::text = e.target_id
            WHERE e.event_code IN ('LOGIN_SUCCEEDED', 'LOGIN_FAILED')
              AND e.details->>'method' = 'external'
            <if test="provider != null">AND e.details->>'provider' = #{provider}</if>
            <if test="outcome != null">AND e.outcome = #{outcome}</if>
            <if test="from != null">AND e.occurred_at &gt;= #{from}</if>
            <if test="to != null">AND e.occurred_at &lt;= #{to}</if>
            <if test="keyword != null">
              AND (a.display_name ILIKE #{keyword} OR a.login_name ILIKE #{keyword}
                OR e.target_id ILIKE #{keyword} OR e.details::text ILIKE #{keyword})
            </if>
            </script>
            """)
    long countAuthorizations(
            @Param("provider") String provider,
            @Param("outcome") String outcome,
            @Param("keyword") String keyword,
            @Param("from") Instant from,
            @Param("to") Instant to);
}