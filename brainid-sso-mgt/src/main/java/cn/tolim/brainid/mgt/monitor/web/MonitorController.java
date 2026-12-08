package cn.tolim.brainid.mgt.monitor.web;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.monitor.service.HostMonitorService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/monitor")
public final class MonitorController {

    private final HostMonitorService hostMonitor;
    private final SecurityAccess access;

    public MonitorController(HostMonitorService hostMonitor, SecurityAccess access) {
        this.hostMonitor = hostMonitor;
        this.access = access;
    }

    @GetMapping("/host")
    public HostOverviewResponse host() {
        access.requireLoginId();
        return hostMonitor.host();
    }
}