package cn.tolim.brainid.mgpt.sync;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/config/sync")
public class SyncCdcStatusController {

    private final SyncCdcApplicationService service;

    public SyncCdcStatusController(SyncCdcApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "查询同步 CDC 运行状态")
    @GetMapping(value = "/cdc-status", produces = MediaType.APPLICATION_JSON_VALUE)
    public CdcStatus status() {
        return service.status();
    }
}