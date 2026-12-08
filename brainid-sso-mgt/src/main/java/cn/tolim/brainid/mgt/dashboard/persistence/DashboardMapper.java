package cn.tolim.brainid.mgt.dashboard.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DashboardMapper {

    @Select("SELECT count(*) FROM brainid_accounts WHERE status = 'active'")
    long countActiveAccounts();

    @Select("SELECT count(*) FROM brainid_accounts WHERE created_at >= #{from}")
    long countAccountsCreatedSince(@Param("from") Instant from);

    @Select("SELECT count(*) FROM brainid_tenants WHERE status = 'active'")
    long countActiveTenants();

    @Select("SELECT count(*) FROM brainid_tenants WHERE created_at >= #{from}")
    long countTenantsCreatedSince(@Param("from") Instant from);

    @Select("SELECT count(*) FROM brainid_clients WHERE status = 'active'")
    long countActiveClients();

    @Select("SELECT count(*) FROM brainid_clients WHERE created_at >= #{from}")
    long countClientsCreatedSince(@Param("from") Instant from);

    @Select("""
            SELECT count(*)
            FROM brainid_audit_events
            WHERE event_code = #{eventCode} AND occurred_at >= #{from}
            """)
    long countEventsSince(@Param("eventCode") String eventCode, @Param("from") Instant from);

    @Select("""
            SELECT date_trunc('day', occurred_at AT TIME ZONE #{zone})::date AS day,
                   count(*) FILTER (WHERE event_code = 'LOGIN_SUCCEEDED') AS success,
                   count(*) FILTER (WHERE event_code = 'LOGIN_FAILED') AS failure
            FROM brainid_audit_events
            WHERE event_code IN ('LOGIN_SUCCEEDED', 'LOGIN_FAILED') AND occurred_at >= #{from}
            GROUP BY 1
            ORDER BY 1
            """)
    @ConstructorArgs({
            @Arg(column = "day", javaType = LocalDate.class),
            @Arg(column = "success", javaType = Long.class),
            @Arg(column = "failure", javaType = Long.class)
    })
    List<LoginTrendRow> loginTrend(@Param("from") Instant from, @Param("zone") String zone);

    @Select("""
            SELECT details->>'method' AS method,
                   details->>'channel' AS channel,
                   details->>'provider' AS provider,
                   count(*) AS total
            FROM brainid_audit_events
            WHERE event_code = 'LOGIN_SUCCEEDED' AND occurred_at >= #{from}
            GROUP BY 1, 2, 3
            """)
    @ConstructorArgs({
            @Arg(column = "method", javaType = String.class),
            @Arg(column = "channel", javaType = String.class),
            @Arg(column = "provider", javaType = String.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<LoginMethodRow> loginMethods(@Param("from") Instant from);

    @Select("""
            SELECT c.client_id AS client_id, c.name AS name, count(cc.id) AS total
            FROM brainid_clients c
            LEFT JOIN brainid_client_consents cc ON cc.client_id = c.id
            WHERE c.status = 'active'
            GROUP BY c.id, c.client_id, c.name
            ORDER BY total DESC, c.name
            LIMIT #{limit}
            """)
    @ConstructorArgs({
            @Arg(column = "client_id", javaType = String.class),
            @Arg(column = "name", javaType = String.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<ApplicationUsageRow> applicationUsage(@Param("limit") int limit);

    @Select("""
            SELECT e.occurred_at AS occurred_at,
                   coalesce(a.display_name, a.login_name, e.target_id) AS account_name,
                   e.details->>'method' AS method,
                   e.details->>'channel' AS channel,
                   e.details->>'provider' AS provider
            FROM brainid_audit_events e
            LEFT JOIN brainid_accounts a ON a.id::text = e.target_id
            WHERE e.event_code = 'LOGIN_SUCCEEDED'
            ORDER BY e.occurred_at DESC
            LIMIT #{limit}
            """)
    @ConstructorArgs({
            @Arg(column = "occurred_at", javaType = Instant.class),
            @Arg(column = "account_name", javaType = String.class),
            @Arg(column = "method", javaType = String.class),
            @Arg(column = "channel", javaType = String.class),
            @Arg(column = "provider", javaType = String.class)
    })
    List<RecentLoginRow> recentLogins(@Param("limit") int limit);


    @Select("""
            SELECT details->>'reason' AS reason, count(*) AS total
            FROM brainid_audit_events
            WHERE event_code = 'LOGIN_FAILED' AND occurred_at >= #{from}
            GROUP BY 1
            ORDER BY total DESC
            """)
    @ConstructorArgs({
            @Arg(column = "reason", javaType = String.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<FailureReasonRow> failureReasons(@Param("from") Instant from);

    @Select("""
            SELECT e.occurred_at AS occurred_at,
                   coalesce(a.display_name, a.login_name) AS account_name,
                   e.details->>'method' AS method,
                   e.details->>'channel' AS channel,
                   e.details->>'provider' AS provider,
                   e.details->>'reason' AS reason
            FROM brainid_audit_events e
            LEFT JOIN brainid_accounts a ON a.id::text = e.target_id
            WHERE e.event_code = 'LOGIN_FAILED'
            ORDER BY e.occurred_at DESC
            LIMIT #{limit}
            """)
    @ConstructorArgs({
            @Arg(column = "occurred_at", javaType = Instant.class),
            @Arg(column = "account_name", javaType = String.class),
            @Arg(column = "method", javaType = String.class),
            @Arg(column = "channel", javaType = String.class),
            @Arg(column = "provider", javaType = String.class),
            @Arg(column = "reason", javaType = String.class)
    })
    List<RecentFailureRow> recentFailures(@Param("limit") int limit);

    @Select("""
            SELECT coalesce(a.display_name, a.login_name, e.target_id) AS account_name, count(*) AS total
            FROM brainid_audit_events e
            LEFT JOIN brainid_accounts a ON a.id::text = e.target_id
            WHERE e.event_code = 'LOGIN_FAILED' AND e.target_type = 'account' AND e.occurred_at >= #{from}
            GROUP BY 1
            ORDER BY total DESC
            LIMIT #{limit}
            """)
    @ConstructorArgs({
            @Arg(column = "account_name", javaType = String.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<FailedAccountRow> topFailedAccounts(@Param("from") Instant from, @Param("limit") int limit);

    @Select("""
            SELECT event_code, count(*) AS total
            FROM brainid_audit_events
            WHERE event_code IN ('PASSWORD_RESET_SUCCEEDED', 'PASSWORD_RESET_FAILED', 'ACCOUNT_DISABLED',
                                 'PERMISSION_CHANGED', 'IDENTITY_LINKED', 'TOKEN_REVOKED')
              AND occurred_at >= #{from}
            GROUP BY 1
            ORDER BY total DESC
            """)
    @ConstructorArgs({
            @Arg(column = "event_code", javaType = String.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<SecurityEventRow> securityEvents(@Param("from") Instant from);

    record LoginTrendRow(LocalDate day, Long success, Long failure) {
    }

    record LoginMethodRow(String method, String channel, String provider, Long total) {
    }

    record ApplicationUsageRow(String clientId, String name, Long total) {
    }

    record RecentLoginRow(
            Instant occurredAt, String accountName, String method, String channel, String provider) {
    }
    record FailureReasonRow(String reason, Long total) {
    }

    record RecentFailureRow(
            Instant occurredAt,
            String accountName,
            String method,
            String channel,
            String provider,
            String reason) {
    }

    record FailedAccountRow(String accountName, Long total) {
    }

    record SecurityEventRow(String eventCode, Long total) {
    }

}