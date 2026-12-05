package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiVersion.PREFIX + "/radius")
public class RadiusStatusController {

    private final RadiusStatusService statusService;

    public RadiusStatusController(RadiusStatusService statusService) {
        this.statusService = statusService;
    }

    @GetMapping("/status")
    public RadiusStatus status() {
        return statusService.status();
    }
}