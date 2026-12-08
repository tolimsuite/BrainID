package cn.tolim.brainid.mgt.monitor.web;

import java.util.List;

public record ApiRequestOverviewResponse(
        long todayRequests,
        long monthRequests,
        long totalRequests,
        long totalDurationSeconds,
        long averageDurationMillis,
        long slowRequests,
        long located,
        long unlocated,
        long overseas,
        String granularity,
        List<ApiRequestProvinceCount> provinces,
        List<ApiRequestCountryCount> countries,
        List<ApiRequestTrendPoint> trend,
        List<ApiRequestPathCount> topPaths,
        List<ApiRequestDurationBucket> durationBuckets) {
}