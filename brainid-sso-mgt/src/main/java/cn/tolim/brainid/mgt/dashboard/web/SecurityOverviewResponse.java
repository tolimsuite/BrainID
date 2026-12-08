package cn.tolim.brainid.mgt.dashboard.web;

import java.util.List;

public record SecurityOverviewResponse(
        long failures,
        long todayFailures,
        List<FailureTrendPoint> failureTrend,
        List<FailureReasonCount> failureReasons,
        List<RecentFailure> recentFailures,
        List<FailedAccount> topFailedAccounts,
        List<SecurityEventCount> securityEvents) {
}