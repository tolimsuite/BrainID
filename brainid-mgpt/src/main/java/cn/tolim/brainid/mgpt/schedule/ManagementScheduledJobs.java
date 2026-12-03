package cn.tolim.brainid.mgpt.schedule;

import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionCategory;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import cn.tolim.brainid.mgpt.application.manifest.ApplicationManifestSyncService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ManagementScheduledJobs {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ManagementScheduledJobs.class);

    private final SessionManager sessionManager;
    private final OrganizationsService organizationsService;
    private final GroupsService groupsService;
    private final RolesService rolesService;
    private final InstitutionsService institutionsService;
    private final AuthorizationVersionService versionService;
    private final AppsService appsService;
    private final ApplicationManifestSyncService manifestSyncService;

    public ManagementScheduledJobs(SessionManager sessionManager,
                                   OrganizationsService organizationsService,
                                   GroupsService groupsService,
                                   RolesService rolesService,
                                   InstitutionsService institutionsService,
                                   AuthorizationVersionService versionService,
                                   AppsService appsService,
                                   ApplicationManifestSyncService manifestSyncService) {
        this.sessionManager = sessionManager;
        this.organizationsService = organizationsService;
        this.groupsService = groupsService;
        this.rolesService = rolesService;
        this.institutionsService = institutionsService;
        this.versionService = versionService;
        this.appsService = appsService;
        this.manifestSyncService = manifestSyncService;
    }

    @Scheduled(cron = "${brainid.job.cron.session-cleanup:0 0/10 * * * ?}")
    public void cleanExpiredManagementSessions() {
        int activeSessions = 0;
        for (HistoryLogin login : sessionManager.querySessions(SessionCategory.MGMT)) {
            Session session = sessionManager.get(login.getSessionId());
            if (session == null) {
                sessionManager.terminate(
                        login.getSessionId(), login.getUserId(), login.getUsername());
            } else {
                activeSessions++;
            }
        }
        LOGGER.info("Management session cleanup completed, activeSessions={}", activeSessions);
    }

    @Scheduled(cron = "${brainid.job.cron.org-paths:0 0/30 * * * ?}")
    public void rebuildOrganizationPaths() {
        organizationsService.reorgNamePath(null);
        bumpAllTenants();
        LOGGER.info("Organization path rebuild completed");
    }

    @Scheduled(cron = "${brainid.job.cron.schedule:0 0 0/1 * * ?}")
    public void refreshDynamicGroups() {
        groupsService.refreshAllDynamicGroups();
        bumpAllTenants();
        LOGGER.info("Dynamic group refresh completed");
    }

    @Scheduled(cron = "${brainid.job.cron.schedule:0 0 0/1 * * ?}")
    public void refreshDynamicRoles() {
        rolesService.refreshAllDynamicRoles();
        bumpAllTenants();
        LOGGER.info("Dynamic role refresh completed");
    }

    @Scheduled(cron = "${brainid.job.cron.manifest-sync:0 0/5 * * * ?}")
    public void syncApplicationManifests() {
        int synced = 0;
        int failed = 0;
        for (Apps app : appsService.query(new Apps())) {
            if (StringUtils.isBlank(app.getLoginUrl())) {
                continue;
            }
            try {
                manifestSyncService.sync(
                        app.getId(),
                        app.getInstId(),
                        StringUtils.isBlank(app.getCreatedBy())
                                ? "brainid-manifest"
                                : app.getCreatedBy());
                synced++;
            } catch (RuntimeException exception) {
                failed++;
                LOGGER.warn(
                        "Scheduled manifest sync failed: appId={}",
                        app.getId(),
                        exception);
            }
        }
        LOGGER.info(
                "Application manifest sync completed, synced={}, failed={}",
                synced,
                failed);
    }

    private void bumpAllTenants() {
        institutionsService.query(new Institutions()).stream()
                .map(Institutions::getId)
                .distinct()
                .forEach(versionService::bumpTenant);
    }
}
