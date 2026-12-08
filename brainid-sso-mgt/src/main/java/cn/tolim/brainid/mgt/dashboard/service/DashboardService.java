package cn.tolim.brainid.mgt.dashboard.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.mgt.dashboard.persistence.DashboardMapper;
import cn.tolim.brainid.mgt.dashboard.persistence.DashboardMapper.ApplicationUsageRow;
import cn.tolim.brainid.mgt.dashboard.persistence.DashboardMapper.LoginMethodRow;
import cn.tolim.brainid.mgt.dashboard.persistence.DashboardMapper.LoginTrendRow;
import cn.tolim.brainid.mgt.dashboard.persistence.DashboardMapper.FailedAccountRow;
import cn.tolim.brainid.mgt.dashboard.persistence.DashboardMapper.FailureReasonRow;
import cn.tolim.brainid.mgt.dashboard.persistence.DashboardMapper.RecentFailureRow;
import cn.tolim.brainid.mgt.dashboard.persistence.DashboardMapper.RecentLoginRow;
import cn.tolim.brainid.mgt.dashboard.persistence.DashboardMapper.SecurityEventRow;
import cn.tolim.brainid.mgt.dashboard.web.ApplicationUsage;
import cn.tolim.brainid.mgt.dashboard.web.DashboardOverviewResponse;
import cn.tolim.brainid.mgt.dashboard.web.LoginMethodCount;
import cn.tolim.brainid.mgt.dashboard.web.FailedAccount;
import cn.tolim.brainid.mgt.dashboard.web.FailureReasonCount;
import cn.tolim.brainid.mgt.dashboard.web.FailureTrendPoint;
import cn.tolim.brainid.mgt.dashboard.web.RecentFailure;
import cn.tolim.brainid.mgt.dashboard.web.RecentLogin;
import cn.tolim.brainid.mgt.dashboard.web.SecurityEventCount;
import cn.tolim.brainid.mgt.dashboard.web.SecurityOverviewResponse;
import cn.tolim.brainid.mgt.dashboard.web.TrendPoint;

public final class DashboardService {

    private static final int APPLICATION_LIMIT = 5;
    private static final int RECENT_LOGIN_LIMIT = 5;

    private final DashboardMapper mapper;
    private final Clock clock;

    public DashboardService(DashboardMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    public DashboardOverviewResponse overview(int days) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.ofInstant(clock.instant(), zone);
        Instant todayStart = today.atStartOfDay(zone).toInstant();
        Instant from = today.minusDays(days - 1L).atStartOfDay(zone).toInstant();

        long accounts = mapper.countActiveAccounts();
        long tenants = mapper.countActiveTenants();
        long applications = mapper.countActiveClients();
        long newAccounts = mapper.countAccountsCreatedSince(from);
        long newTenants = mapper.countTenantsCreatedSince(from);
        long newApplications = mapper.countClientsCreatedSince(from);
        long todayLogins = mapper.countEventsSince(AuditEventCodes.LOGIN_SUCCEEDED, todayStart);
        long successes = mapper.countEventsSince(AuditEventCodes.LOGIN_SUCCEEDED, from);
        long failures = mapper.countEventsSince(AuditEventCodes.LOGIN_FAILED, from);
        int successRate = successes + failures == 0
                ? 0
                : (int) Math.round(successes * 100.0 / (successes + failures));

        Map<LocalDate, LoginTrendRow> recordedTrend = new HashMap<>();
        for (LoginTrendRow row : mapper.loginTrend(from, zone.getId())) {
            recordedTrend.put(row.day(), row);
        }
        List<TrendPoint> trend = new ArrayList<>();
        for (LocalDate day = today.minusDays(days - 1L); !day.isAfter(today); day = day.plusDays(1)) {
            LoginTrendRow row = recordedTrend.get(day);
            trend.add(new TrendPoint(
                    day.toString(),
                    row == null ? 0L : row.success(),
                    row == null ? 0L : row.failure()));
        }

        Map<String, Long> methodTotals = new HashMap<>();
        for (LoginMethodRow row : mapper.loginMethods(from)) {
            methodTotals.merge(methodKey(row.method(), row.channel(), row.provider()), row.total(), Long::sum);
        }
        List<LoginMethodCount> loginMethods = methodTotals.entrySet().stream()
                .map(entry -> new LoginMethodCount(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingLong(LoginMethodCount::count).reversed())
                .toList();

        List<ApplicationUsage> applicationUsage = mapper.applicationUsage(APPLICATION_LIMIT).stream()
                .map(row -> new ApplicationUsage(row.clientId(), row.name(), row.total()))
                .toList();

        List<RecentLogin> recentLogins = mapper.recentLogins(RECENT_LOGIN_LIMIT).stream()
                .map(row -> new RecentLogin(
                        row.accountName(),
                        methodKey(row.method(), row.channel(), row.provider()),
                        row.occurredAt()))
                .toList();

        return new DashboardOverviewResponse(
                accounts,
                tenants,
                applications,
                todayLogins,
                newAccounts,
                newTenants,
                newApplications,
                successRate,
                successes,
                failures,
                trend,
                loginMethods,
                List.of(),
                applicationUsage,
                recentLogins);
    }

    public SecurityOverviewResponse securityOverview(int days) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.ofInstant(clock.instant(), zone);
        Instant todayStart = today.atStartOfDay(zone).toInstant();
        Instant from = today.minusDays(days - 1L).atStartOfDay(zone).toInstant();

        long failures = mapper.countEventsSince(AuditEventCodes.LOGIN_FAILED, from);
        long todayFailures = mapper.countEventsSince(AuditEventCodes.LOGIN_FAILED, todayStart);

        Map<LocalDate, Long> recordedTrend = new HashMap<>();
        for (LoginTrendRow row : mapper.loginTrend(from, zone.getId())) {
            recordedTrend.put(row.day(), row.failure());
        }
        List<FailureTrendPoint> failureTrend = new ArrayList<>();
        for (LocalDate day = today.minusDays(days - 1L); !day.isAfter(today); day = day.plusDays(1)) {
            failureTrend.add(new FailureTrendPoint(day.toString(), recordedTrend.getOrDefault(day, 0L)));
        }

        List<FailureReasonCount> failureReasons = mapper.failureReasons(from).stream()
                .map(row -> new FailureReasonCount(row.reason(), row.total()))
                .toList();
        List<RecentFailure> recentFailures = mapper.recentFailures(RECENT_LOGIN_LIMIT).stream()
                .map(row -> new RecentFailure(
                        row.accountName(),
                        methodKey(row.method(), row.channel(), row.provider()),
                        row.reason(),
                        row.occurredAt()))
                .toList();
        List<FailedAccount> topFailedAccounts = mapper.topFailedAccounts(from, RECENT_LOGIN_LIMIT).stream()
                .map(row -> new FailedAccount(row.accountName(), row.total()))
                .toList();
        List<SecurityEventCount> securityEvents = mapper.securityEvents(from).stream()
                .map(row -> new SecurityEventCount(row.eventCode(), row.total()))
                .toList();

        return new SecurityOverviewResponse(
                failures,
                todayFailures,
                failureTrend,
                failureReasons,
                recentFailures,
                topFailedAccounts,
                securityEvents);
    }

    private static String methodKey(String method, String channel, String provider) {
        String value = method == null ? "" : method;
        return switch (value) {
            case "password" -> "PASSWORD";
            case "verification_code" -> switch (channel == null ? "" : channel) {
                case "email" -> "EMAIL_CODE";
                case "sms" -> "SMS_CODE";
                default -> "VERIFICATION_CODE";
            };
            case "external" -> switch (provider == null ? "" : provider) {
                case "feishu" -> "FEISHU";
                case "dingtalk" -> "DINGTALK";
                default -> "EXTERNAL";
            };
            default -> "OTHER";
        };
    }
}