package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import io.swagger.v3.oas.annotations.Operation;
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

    @Operation(summary = "查询 RADIUS 服务状态")
    @GetMapping("/status")
    public RadiusStatus status() {
        return statusService.status();
    }
}