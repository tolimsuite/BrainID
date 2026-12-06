package cn.tolim.brainid.mgpt.permission;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.entity.RoleMember;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.service.PermissionRoleService;
import cn.tolim.brainid.communal.data.permissions.service.PermissionService;
import cn.tolim.brainid.communal.data.permissions.service.ResourcesService;
import cn.tolim.brainid.communal.data.permissions.service.RoleMemberService;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PermissionApplicationServiceTest {

    private PermissionService permissionService;
    private PermissionRoleService permissionRoleService;
    private AppsService appsService;
    private GroupsService groupsService;
    private ResourcesService resourcesService;
    private RoleMemberService roleMemberService;
    private RolesService rolesService;
    private UserInfoService userInfoService;
    private PermissionApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        permissionService = mock(PermissionService.class);
        permissionRoleService = mock(PermissionRoleService.class);
        appsService = mock(AppsService.class);
        groupsService = mock(GroupsService.class);
        resourcesService = mock(ResourcesService.class);
        roleMemberService = mock(RoleMemberService.class);
        rolesService = mock(RolesService.class);
        userInfoService = mock(UserInfoService.class);
        service = new PermissionApplicationService(
                permissionService,
                permissionRoleService,
                appsService,
                groupsService,
                resourcesService,
                roleMemberService,
                rolesService,
                userInfoService,
                mock(HistorySystemLogsService.class),
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build()));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void permissionRoleUpdateRejectsApplicationFromAnotherTenant() {
        Apps foreignApp = new Apps();
        foreignApp.setId("app-foreign");
        foreignApp.setInstId("inst-2");
        when(appsService.get("app-foreign")).thenReturn(foreignApp);

        assertThatThrownBy(() -> service.updatePermissionRoles(
                new PermissionViews.PermissionRoleRequest(
                        "app-foreign", "role-1", "resource-1"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Application was not found");
        verify(permissionRoleService, never()).insertPermissionRoles(any());
    }

    @Test
    void permissionRoleReadRejectsRoleOutsideTenant() {
        Apps app = new Apps();
        app.setId("app-1");
        app.setInstId("inst-1");
        when(appsService.get("app-1")).thenReturn(app);
        when(rolesService.get("role-foreign", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.permissionRoles(
                "app-1", "role-foreign", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Role was not found");
    }

    @Test
    void resourceCreationRejectsApplicationFromAnotherTenant() {
        Apps foreignApp = new Apps();
        foreignApp.setId("app-foreign");
        foreignApp.setInstId("inst-2");
        when(appsService.get("app-foreign")).thenReturn(foreignApp);

        assertThatThrownBy(() -> service.createResource(
                resourceView("resource-1", "app-foreign"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Application was not found");
        verify(resourcesService, never()).insert(any(Resources.class));
    }

    @Test
    void resourceUpdateCannotMoveResourceToAnotherApplication() {
        Resources existing = new Resources();
        existing.setId("resource-1");
        existing.setAppId("app-1");
        existing.setInstId("inst-1");
        when(resourcesService.get("resource-1", "inst-1")).thenReturn(existing);

        assertThatThrownBy(() -> service.updateResource(
                resourceView("resource-1", "app-2"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be moved");
        verify(resourcesService, never()).update(any(Resources.class));
    }

    @Test
    void protectedRoleCannotBeDeletedByCode() {
        Roles role = new Roles();
        role.setId("role-1");
        role.setRoleCode("ROLE_ADMINISTRATORS");
        when(rolesService.get("role-1", "inst-1")).thenReturn(role);

        service.deleteRoles(List.of("role-1"), currentUser);

        verify(rolesService, never()).deleteById(anyString(), anyString());
    }

    @Test
    void crossTenantResourceReadIsRejected() {
        when(resourcesService.get("resource-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.resource("resource-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Resource was not found");
    }

    @Test
    void resourceCreationRejectsDuplicatePermissionCode() {
        Apps app = new Apps();
        app.setId("app-1");
        app.setInstId("inst-1");
        when(appsService.get("app-1")).thenReturn(app);
        Resources existing = new Resources();
        existing.setId("resource-existing");
        existing.setPermission("api:order:read");
        when(resourcesService.query(any(Query.class))).thenReturn(List.of(existing));

        assertThatThrownBy(() -> service.createResource(
                new PermissionViews.ResourceView(
                        "resource-new", "Orders", "API", null, null,
                        "/orders", "READ", "api:order:read", "app-1", "Portal",
                        null, null, "1", null, null, null, null, null,
                        "inst-1", null), currentUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
        verify(resourcesService, never()).insert(any(Resources.class));
    }

    @Test
    void roleCreationAcceptsParentRoleOfTheSameApplication() {
        when(rolesService.get("parent-1", "inst-1"))
                .thenReturn(role("parent-1", "app-1", "/parent-1/"));
        when(rolesService.insert(any(Roles.class))).thenReturn(true);

        service.createRole(roleView(null, "ROLE_CHILD", "app-1", "parent-1"), currentUser);

        ArgumentCaptor<Roles> saved = ArgumentCaptor.forClass(Roles.class);
        verify(rolesService).insert(saved.capture());
        assertThat(saved.getValue().getParentId()).isEqualTo("parent-1");
        assertThat(saved.getValue().getCodePath())
                .isEqualTo("/parent-1/" + saved.getValue().getId() + "/");
    }

    @Test
    void roleCreationRejectsParentOutsideTenant() {
        when(rolesService.get("parent-foreign", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.createRole(
                roleView(null, "ROLE_CHILD", "app-1", "parent-foreign"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Parent role was not found");
        verify(rolesService, never()).insert(any(Roles.class));
    }

    @Test
    void roleCreationRejectsParentFromAnotherApplication() {
        when(rolesService.get("parent-1", "inst-1"))
                .thenReturn(role("parent-1", "app-2", "/parent-1/"));

        assertThatThrownBy(() -> service.createRole(
                roleView(null, "ROLE_CHILD", "app-1", "parent-1"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("same application");
        verify(rolesService, never()).insert(any(Roles.class));
    }

    @Test
    void roleUpdateRejectsItselfAsParent() {
        Roles existing = role("role-root", "app-1", "/role-root/");
        when(rolesService.get("role-root", "inst-1")).thenReturn(existing);

        assertThatThrownBy(() -> service.updateRole(
                roleView("role-root", "role-root", "app-1", "role-root"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot inherit from itself or its descendants");
        verify(rolesService, never()).update(any(Roles.class));
    }

    @Test
    void roleUpdateRejectsDescendantAsParent() {
        Roles existing = role("role-root", "app-1", "/role-root/");
        Roles descendant = role("role-child", "app-1", "/role-root/role-child/");
        when(rolesService.get("role-root", "inst-1")).thenReturn(existing);
        when(rolesService.get("role-child", "inst-1")).thenReturn(descendant);

        assertThatThrownBy(() -> service.updateRole(
                roleView("role-root", "role-root", "app-1", "role-child"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot inherit from itself or its descendants");
        verify(rolesService, never()).update(any(Roles.class));
    }

    @Test
    void roleCreationRejectsInheritanceDeeperThanTheLimit() {
        when(rolesService.get("role-8", "inst-1")).thenReturn(role("role-8", "app-1",
                "/role-1/role-2/role-3/role-4/role-5/role-6/role-7/role-8/"));

        assertThatThrownBy(() -> service.createRole(
                roleView(null, "ROLE_CHILD", "app-1", "role-8"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("must not exceed 8");
        verify(rolesService, never()).insert(any(Roles.class));
    }

    @Test
    void roleUpdateRejectsDescendantSubtreeDeeperThanTheLimit() {
        Roles existing = role("role-a", "app-1", "/role-a/");
        when(rolesService.get("role-a", "inst-1")).thenReturn(existing);
        when(rolesService.get("role-parent", "inst-1")).thenReturn(role("role-parent",
                "app-1", "/p1/p2/p3/p4/role-parent/"));
        when(rolesService.maxSubtreeDepth("inst-1", "/role-a/", "role-a")).thenReturn(4);

        assertThatThrownBy(() -> service.updateRole(
                roleView("role-a", "role-a", "app-1", "role-parent"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("must not exceed 8");
        verify(rolesService, never()).update(any(Roles.class));
        verify(rolesService, never()).updateHierarchy(anyString(), anyString(), any(), any());
    }

    @Test
    void groupRoleMemberRequiresExistingGroup() {
        when(rolesService.get("role-1", "inst-1"))
                .thenReturn(role("role-1", "app-1", "/role-1/"));
        when(groupsService.get("group-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.addRoleMembers(
                new PermissionViews.RoleMemberRequest(null, "role-1", "Role", "group-1",
                        "Group", "GROUP", null), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Group was not found");
        verify(roleMemberService, never()).insert(any(RoleMember.class));
    }

    @Test
    void groupRoleMemberIsStoredWithTheGroupType() {
        when(rolesService.get("role-1", "inst-1"))
                .thenReturn(role("role-1", "app-1", "/role-1/"));
        when(groupsService.get("group-1", "inst-1")).thenReturn(new Groups());
        when(roleMemberService.insert(any(RoleMember.class))).thenReturn(true);

        service.addRoleMembers(new PermissionViews.RoleMemberRequest(
                null, "role-1", "Role", "group-1", "Group", "GROUP-DYNAMIC", null),
                currentUser);

        ArgumentCaptor<RoleMember> saved = ArgumentCaptor.forClass(RoleMember.class);
        verify(roleMemberService).insert(saved.capture());
        assertThat(saved.getValue().getMemberId()).isEqualTo("group-1");
        assertThat(saved.getValue().getType()).isEqualTo("GROUP-DYNAMIC");
        assertThat(saved.getValue().getInstId()).isEqualTo("inst-1");
    }

    @Test
    void roleChainReturnsAncestorsInInheritanceOrder() {
        Roles root = role("role-root", "app-1", "/role-root/");
        Roles leaf = role("role-leaf", "app-1", "/role-root/role-leaf/");
        when(rolesService.get("role-leaf", "inst-1")).thenReturn(leaf);
        when(rolesService.inheritanceChain(leaf, "inst-1")).thenReturn(List.of(root, leaf));

        PermissionViews.RoleChainView chain = service.roleChain("role-leaf", currentUser);

        assertThat(chain.role().id()).isEqualTo("role-leaf");
        assertThat(chain.ancestors())
                .extracting(PermissionViews.RoleView::id)
                .containsExactly("role-root");
    }

    @Test
    void effectiveRolesMapInheritedRolesOfTheUser() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user);
        when(rolesService.queryEffectiveRolesByUserId("user-1", "inst-1"))
                .thenReturn(List.of(role("role-leaf", "app-1", "/role-root/role-leaf/"),
                        role("role-root", "app-1", "/role-root/")));

        assertThat(service.effectiveRoles("user-1", currentUser))
                .extracting(PermissionViews.RoleView::id)
                .containsExactly("role-leaf", "role-root");
    }

    @Test
    void effectiveRolesRejectUserOutsideTenant() {
        when(userInfoService.get("user-foreign", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.effectiveRoles("user-foreign", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User was not found");
    }

    @Test
    void roleMemberCountReadsThroughTheTenantRole() {
        when(rolesService.get("role-1", "inst-1"))
                .thenReturn(role("role-1", "app-1", "/role-1/"));
        when(roleMemberService.countMembers("role-1", "inst-1")).thenReturn(3);

        assertThat(service.roleMemberCount("role-1", currentUser)).isEqualTo(3);
    }

    private static PermissionViews.RoleView roleView(String id, String roleCode,
                                                     String appId, String parentId) {
        return new PermissionViews.RoleView(id, roleCode, "Role", "STATIC", null, 0,
                null, 1, appId, List.of(), null, null, null, null, null, null,
                parentId, null);
    }

    private static Roles role(String id, String appId, String codePath) {
        Roles role = new Roles();
        role.setId(id);
        role.setRoleCode(id);
        role.setRoleName("Role " + id);
        role.setAppId(appId);
        role.setCodePath(codePath);
        return role;
    }

    private static PermissionViews.ResourceView resourceView(String id, String appId) {
        return new PermissionViews.ResourceView(
                id, "Orders", "MENU", null, null, "/orders",
                null, null, appId, null, null, null,
                "1", null, null, null, null, null, "inst-1", null);
    }
}
