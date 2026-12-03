package cn.tolim.brainid.mgpt.application.manifest;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;

@Service
public class ApplicationManifestSyncService {

    private final AppsService appsService;
    private final ApplicationManifestFetcher fetcher;
    private final ApplicationManifestImporter importer;

    public ApplicationManifestSyncService(
            AppsService appsService,
            ApplicationManifestFetcher fetcher,
            ApplicationManifestImporter importer) {
        this.appsService = appsService;
        this.fetcher = fetcher;
        this.importer = importer;
    }

    public ApplicationManifestSyncResult sync(
            String appId, UserInfo actor) {
        return sync(appId, actor.getInstId(), actor.getId());
    }

    public ApplicationManifestSyncResult sync(
            String appId, String instId, String actorId) {
        Apps app = appsService.get(appId);
        if (app == null || !instId.equals(app.getInstId())) {
            throw new NotFoundException(
                    "APPLICATION_NOT_FOUND",
                    "Application was not found: " + appId);
        }
        ApplicationManifestFetcher.FetchedManifest fetched = fetcher.fetch(app);
        return importer.importManifest(
                app,
                fetched.manifest(),
                systemUser(instId, actorId),
                fetched.uri().toString());
    }

    private static UserInfo systemUser(String instId, String actorId) {
        UserInfo user = new UserInfo();
        user.setId(actorId == null || actorId.isBlank()
                ? "brainid-manifest"
                : actorId);
        user.setUsername(user.getId());
        user.setDisplayName(user.getId());
        user.setInstId(instId);
        user.setStatus(1);
        return user;
    }
}
