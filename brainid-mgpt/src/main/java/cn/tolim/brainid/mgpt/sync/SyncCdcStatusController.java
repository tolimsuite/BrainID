package cn.tolim.brainid.mgpt.sync;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/config/sync")
public class SyncCdcStatusController {

    private final SyncCdcApplicationService service;

    public SyncCdcStatusController(SyncCdcApplicationService service) {
        this.service = service;
    }

    @GetMapping(value = "/cdc-status", produces = MediaType.APPLICATION_JSON_VALUE)
    public CdcStatus status() {
        return service.status();
    }
}