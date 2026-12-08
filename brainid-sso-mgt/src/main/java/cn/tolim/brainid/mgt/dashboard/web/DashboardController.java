package cn.tolim.brainid.mgt.dashboard.web;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.dashboard.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dashboard")
public final class DashboardController {

    private final DashboardService dashboard;
    private final SecurityAccess access;

    public DashboardController(DashboardService dashboard, SecurityAccess access) {
        this.dashboard = dashboard;
        this.access = access;
    }

    @GetMapping("/overview")
    public DashboardOverviewResponse overview(
            @RequestParam(name = "days", defaultValue = "30") int days) {
        access.requireLoginId();
        requireValidDays(days);
        return dashboard.overview(days);
    }

    @GetMapping("/security")
    public SecurityOverviewResponse security(
            @RequestParam(name = "days", defaultValue = "30") int days) {
        access.requireLoginId();
        requireValidDays(days);
        return dashboard.securityOverview(days);
    }

    private static void requireValidDays(int days) {
        if (days < 1 || days > 90) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "days must be between 1 and 90");
        }
    }
}