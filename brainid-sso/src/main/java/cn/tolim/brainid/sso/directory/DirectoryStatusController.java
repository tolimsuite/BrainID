package cn.tolim.brainid.sso.directory;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiVersion.PREFIX + "/directory")
public class DirectoryStatusController {

    private final DirectoryStatusService statusService;

    public DirectoryStatusController(DirectoryStatusService statusService) {
        this.statusService = statusService;
    }

    @GetMapping("/status")
    public DirectoryStatus status() {
        return statusService.status();
    }
}