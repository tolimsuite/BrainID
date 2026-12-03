package cn.tolim.brainid.mgpt.dashboard;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public final class DashboardViews {

    private DashboardViews() {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ReportPoint(
            @JsonProperty("reportcount") Integer reportCount,
            @JsonProperty("reportstring") String reportString,
            @JsonProperty("appname") String appName) {
    }

    public record Dashboard(
            String instId,
            Integer dayCount,
            Integer monthCount,
            Integer newUsers,
            Integer onlineUsers,
            Integer activeUsers,
            Integer totalUsers,
            Integer totalDepts,
            Integer totalApps,
            Integer totalGroups,
            List<ReportPoint> reportMonth,
            List<ReportPoint> reportDayHour,
            List<ReportPoint> reportProvince,
            List<ReportPoint> reportCountry,
            List<ReportPoint> reportBrowser,
            List<ReportPoint> reportApp) {
    }
}
