package cn.tolim.brainid.mgpt.schedule;

import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionCategory;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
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

    public ManagementScheduledJobs(SessionManager sessionManager,
                                   OrganizationsService organizationsService,
                                   GroupsService groupsService,
                                   RolesService rolesService) {
        this.sessionManager = sessionManager;
        this.organizationsService = organizationsService;
        this.groupsService = groupsService;
        this.rolesService = rolesService;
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
        LOGGER.info("Organization path rebuild completed");
    }

    @Scheduled(cron = "${brainid.job.cron.schedule:0 0 0/1 * * ?}")
    public void refreshDynamicGroups() {
        groupsService.refreshAllDynamicGroups();
        LOGGER.info("Dynamic group refresh completed");
    }

    @Scheduled(cron = "${brainid.job.cron.schedule:0 0 0/1 * * ?}")
    public void refreshDynamicRoles() {
        rolesService.refreshAllDynamicRoles();
        LOGGER.info("Dynamic role refresh completed");
    }
}