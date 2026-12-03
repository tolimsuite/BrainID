package cn.tolim.brainid.mgpt.application.manifest;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/apps")
public class ApplicationManifestController {

    private final ApplicationManifestSyncService service;

    public ApplicationManifestController(ApplicationManifestSyncService service) {
        this.service = service;
    }

    @PostMapping("/{id}/manifest/sync")
    public ApplicationManifestSyncResult sync(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return service.sync(id, currentUser);
    }
}
