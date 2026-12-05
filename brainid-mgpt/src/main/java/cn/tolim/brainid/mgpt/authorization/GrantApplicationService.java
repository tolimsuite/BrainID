package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authorization.ProjectGrant;
import cn.tolim.brainid.communal.data.authorization.ProjectGrantRepository;
import cn.tolim.brainid.communal.data.authorization.UserGrant;
import cn.tolim.brainid.communal.data.authorization.UserGrantRepository;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class GrantApplicationService {

    private final UserGrantRepository userGrantRepository;
    private final ProjectGrantRepository projectGrantRepository;
    private final UserInfoService userInfoService;
    private final AppsService appsService;
    private final OrganizationsService organizationsService;
    private final RolesService rolesService;

    public GrantApplicationService(UserGrantRepository userGrantRepository,
                                   ProjectGrantRepository projectGrantRepository,
                                   UserInfoService userInfoService,
                                   AppsService appsService,
                                   OrganizationsService organizationsService,
                                   RolesService rolesService) {
        this.userGrantRepository = userGrantRepository;
        this.projectGrantRepository = projectGrantRepository;
        this.userInfoService = userInfoService;
        this.appsService = appsService;
        this.organizationsService = organizationsService;
        this.rolesService = rolesService;
    }

    @Transactional(readOnly = true)
    public AuthorizationPage<GrantViews.UserGrantView> userGrants(String userId, String appId,
                                                                 int page, int size,
                                                                 UserInfo currentUser) {
        String instId = currentUser.getInstId();
        long total = userGrantRepository.count(instId, userId, appId);
        List<GrantViews.UserGrantView> rows = userGrantRepository
                .list(instId, userId, appId, AuthorizationPage.pageSize(size),
                        AuthorizationPage.offset(page, size))
                .stream()
                .map(GrantApplicationService::userGrantView)
                .toList();
        return new AuthorizationPage<>(AuthorizationPage.pageNumber(page),
                AuthorizationPage.pageSize(size), total, rows);
    }

    @Transactional
    public GrantViews.UserGrantView createUserGrant(GrantViews.UserGrantCreateRequest request,
                                                    UserInfo currentUser) {
        String instId = currentUser.getInstId();
        requireUser(instId, request.userId());
        requireApplication(instId, request.appId());
        requireRole(instId, request.roleId());
        if (request.orgId() != null && !request.orgId().isBlank()) {
            requireOrganization(instId, request.orgId());
        }
        UserGrant grant = userGrantRepository.insert(instId, request.userId(), request.appId(),
                blankToNull(request.orgId()), request.roleId(), currentUser.getId());
        return userGrantView(grant);
    }

    @Transactional
    public void deleteUserGrant(String id, UserInfo currentUser) {
        if (!userGrantRepository.delete(currentUser.getInstId(), id)) {
            throw new NotFoundException("USER_GRANT_NOT_FOUND",
                    "User grant was not found: " + id);
        }
    }

    @Transactional(readOnly = true)
    public AuthorizationPage<GrantViews.ProjectGrantView> projectGrants(String appId, String orgId,
                                                                       int page, int size,
                                                                       UserInfo currentUser) {
        String instId = currentUser.getInstId();
        long total = projectGrantRepository.count(instId, appId, orgId);
        List<GrantViews.ProjectGrantView> rows = projectGrantRepository
                .list(instId, appId, orgId, AuthorizationPage.pageSize(size),
                        AuthorizationPage.offset(page, size))
                .stream()
                .map(GrantApplicationService::projectGrantView)
                .toList();
        return new AuthorizationPage<>(AuthorizationPage.pageNumber(page),
                AuthorizationPage.pageSize(size), total, rows);
    }

    @Transactional
    public GrantViews.ProjectGrantView createProjectGrant(
            GrantViews.ProjectGrantCreateRequest request, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        requireApplication(instId, request.appId());
        requireOrganization(instId, request.orgId());
        requireRole(instId, request.roleId());
        ProjectGrant grant = projectGrantRepository.insert(instId, request.appId(),
                request.orgId(), request.roleId(), currentUser.getId());
        return projectGrantView(grant);
    }

    @Transactional
    public void deleteProjectGrant(String id, UserInfo currentUser) {
        if (!projectGrantRepository.delete(currentUser.getInstId(), id)) {
            throw new NotFoundException("PROJECT_GRANT_NOT_FOUND",
                    "Project grant was not found: " + id);
        }
    }

    private void requireUser(String instId, String userId) {
        if (userInfoService.get(userId, instId) == null) {
            throw new NotFoundException("USER_NOT_FOUND", "User was not found: " + userId);
        }
    }

    private void requireApplication(String instId, String appId) {
        Apps application = appsService.get(appId);
        if (application == null || !instId.equals(application.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND",
                    "Application was not found: " + appId);
        }
    }

    private void requireOrganization(String instId, String orgId) {
        if (organizationsService.get(orgId, instId) == null) {
            throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                    "Organization was not found: " + orgId);
        }
    }

    private void requireRole(String instId, String roleId) {
        if (rolesService.get(roleId, instId) == null) {
            throw new NotFoundException("ROLE_NOT_FOUND", "Role was not found: " + roleId);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static GrantViews.UserGrantView userGrantView(UserGrant grant) {
        return new GrantViews.UserGrantView(grant.id(), grant.userId(), grant.appId(),
                grant.orgId(), grant.roleId(), grant.createdBy(), grant.createdDate());
    }

    private static GrantViews.ProjectGrantView projectGrantView(ProjectGrant grant) {
        return new GrantViews.ProjectGrantView(grant.id(), grant.appId(), grant.orgId(),
                grant.roleId(), grant.createdBy(), grant.createdDate());
    }
}