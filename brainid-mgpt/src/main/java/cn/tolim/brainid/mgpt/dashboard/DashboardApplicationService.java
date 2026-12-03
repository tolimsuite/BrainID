package cn.tolim.brainid.mgpt.dashboard;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.report.entity.InstDto;
import cn.tolim.brainid.communal.data.report.service.ReportService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class DashboardApplicationService {

    private final ReportService reportService;
    private final AdminDtoMapper dtoMapper;

    public DashboardApplicationService(ReportService reportService,
                                       AdminDtoMapper dtoMapper) {
        this.reportService = reportService;
        this.dtoMapper = dtoMapper;
    }

    public DashboardViews.Dashboard dashboard(UserInfo currentUser) {
        InstDto institution = new InstDto(currentUser.getInstId());
        return new DashboardViews.Dashboard(
                currentUser.getInstId(),
                reportService.analysisDayCount(institution),
                reportService.analysisMonthCount(institution),
                reportService.analysisNewUsers(institution),
                reportService.analysisOnlineUsers(institution),
                reportService.analysisActiveUsers(institution),
                reportService.totalUsers(institution),
                reportService.totalDepts(institution),
                reportService.totalApps(institution),
                reportService.totalGroups(institution),
                points(reportService.analysisMonth(institution)),
                points(reportService.analysisDayHour(institution)),
                points(reportService.analysisProvince(institution)),
                points(reportService.analysisCountry(institution)),
                points(reportService.analysisBrowser(institution)),
                points(reportService.analysisApp(institution)));
    }

    private List<DashboardViews.ReportPoint> points(List<Map<String, Object>> points) {
        return points.stream()
                .map(point -> dtoMapper.view(point, DashboardViews.ReportPoint.class))
                .toList();
    }
}
