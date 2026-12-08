package cn.tolim.brainid.mgt.dashboard.web;

import java.util.List;

public record DashboardOverviewResponse(
        long accounts,
        long tenants,
        long applications,
        long todayLogins,
        long newAccounts,
        long newTenants,
        long newApplications,
        int successRate,
        long successes,
        long failures,
        List<TrendPoint> trend,
        List<LoginMethodCount> loginMethods,
        List<DeviceCount> devices,
        List<ApplicationUsage> applicationUsage,
        List<RecentLogin> recentLogins) {
}