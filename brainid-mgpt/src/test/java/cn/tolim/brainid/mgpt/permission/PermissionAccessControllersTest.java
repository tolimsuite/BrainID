package cn.tolim.brainid.mgpt.permission;

import cn.tolim.brainid.mgpt.access.AccessApplicationService;
import cn.tolim.brainid.mgpt.access.AccessController;
import cn.tolim.brainid.mgpt.access.AccessViews;
import cn.tolim.brainid.mgpt.history.HistoryApplicationService;
import cn.tolim.brainid.mgpt.history.HistoryController;
import cn.tolim.brainid.mgpt.history.HistoryViews;
import cn.tolim.brainid.mgpt.session.SessionApplicationService;
import cn.tolim.brainid.mgpt.session.SessionController;
import cn.tolim.brainid.mgpt.session.SessionViews;
import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.ApiExceptionHandler;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PermissionAccessControllersTest {

    private AccessApplicationService accessService;
    private SessionApplicationService sessionService;
    private PermissionApplicationService permissionService;
    private HistoryApplicationService historyService;
    private UserInfo currentUser;
    private HandlerMethodArgumentResolver currentUserResolver;

    @BeforeEach
    void setUp() {
        accessService = mock(AccessApplicationService.class);
        sessionService = mock(SessionApplicationService.class);
        permissionService = mock(PermissionApplicationService.class);
        historyService = mock(HistoryApplicationService.class);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        currentUser.setSessionId("session-admin");
        currentUserResolver = new CurrentUserResolver(currentUser);
    }

    @Test
    void accessEndpointsPreserveLegacyEnvelopeAndCrud() throws Exception {
        when(accessService.appsInGroup(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(sampleAccess())));
        MockMvc mvc = mvc(new AccessController(accessService));

        mvc.perform(get("/access/access/appsInGroup?groupId=group-1&pageNumber=1&pageSize=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(2))
                .andExpect(jsonPath("$.data.rows[0].appId").value("app-1"));
        mvc.perform(post("/access/access/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":\"group-1\",\"appId\":\"app-1,app-2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mvc.perform(delete("/access/access/delete?ids=access-1"))
                .andExpect(status().isOk());
    }

    @Test
    void sessionEndpointsFetchAndTerminate() throws Exception {
        when(sessionService.fetch(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(sampleLogin())));
        MockMvc mvc = mvc(new SessionController(sessionService));

        mvc.perform(get("/access/session/fetch?pageNumber=1&pageSize=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows[0].sessionId").value("session-1"));
        mvc.perform(post("/access/session/terminate?ids=session-1,session-2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void permissionEndpointsReadAndReplaceAssignments() throws Exception {
        when(permissionService.permissions(eq("app-1"), eq("group-1"), any()))
                .thenReturn(List.of(new PermissionViews.PermissionView(
                        "permission-1", "app-1", "group-1", "resource-1",
                        1, "inst-1", "BrainID")));
        when(permissionService.permissionRoles(eq("app-1"), eq("role-1"), any()))
                .thenReturn(List.of(samplePermissionRole()));
        MockMvc permission = mvc(new PermissionController(permissionService));
        MockMvc permissionRole = mvc(new PermissionRoleController(permissionService));

        permission.perform(get("/permissions/permission/get?appId=app-1&groupId=group-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].resourceId").value("resource-1"));
        permission.perform(put("/permissions/permission/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appId\":\"app-1\",\"groupId\":\"group-1\",\"resourceId\":\"resource-1\"}"))
                .andExpect(status().isOk());
        permissionRole.perform(get("/permissions/permissionRole/get?appId=app-1&roleId=role-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].roleId").value("role-1"));
        permissionRole.perform(put("/permissions/permissionRole/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"appId\":\"app-1\",\"roleId\":\"role-1\",\"resourceId\":\"resource-1\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void resourceEndpointsCoverPagingTreeAndCrud() throws Exception {
        PermissionViews.ResourceView resource = sampleResource();
        when(permissionService.resources(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(resource)));
        when(permissionService.queryResources(any(), any())).thenReturn(List.of(resource));
        when(permissionService.resource(eq("resource-1"), any())).thenReturn(resource);
        when(permissionService.resourceTree(any(), any())).thenReturn(
                new PermissionViews.TreeAttributesView(
                        new PermissionViews.TreeNodeView("app-1", null, "App",
                                null, null, "app-1", null, null, true, false, null),
                        List.of(new PermissionViews.TreeNodeView(
                                "resource-1", null, "Orders", null, null,
                                "app-1", null, "App", false, true, resource)),
                        1));
        MockMvc mvc = mvc(new ResourcesController(permissionService));

        mvc.perform(get("/permissions/resources/fetch?pageNumber=1&pageSize=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows[0].resourceName").value("Orders"));
        mvc.perform(get("/permissions/resources/query"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("resource-1"));
        mvc.perform(get("/permissions/resources/get/resource-1"))
                .andExpect(status().isOk());
        mvc.perform(get("/permissions/resources/tree?appId=app-1&appName=App"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nodeCount").value(1));
        mvc.perform(post("/permissions/resources/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resourceJson()))
                .andExpect(status().isOk());
        mvc.perform(put("/permissions/resources/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resourceJson()))
                .andExpect(status().isOk());
        mvc.perform(delete("/permissions/resources/delete?ids=resource-1"))
                .andExpect(status().isOk());
    }

    @Test
    void roleAndRoleMemberEndpointsCoverQueriesAndWrites() throws Exception {
        PermissionViews.RoleView role = sampleRole();
        PermissionViews.RoleMemberView member = sampleRoleMember();
        when(permissionService.roles(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(role)));
        when(permissionService.queryRoles(any(), any())).thenReturn(ApiEnvelope.success());
        when(permissionService.role(eq("role-1"), any())).thenReturn(role);
        when(permissionService.roleChain(eq("role-1"), any())).thenReturn(
                new PermissionViews.RoleChainView(role, List.of()));
        when(permissionService.effectiveRoles(eq("user-1"), any()))
                .thenReturn(List.of(role));
        when(permissionService.roleMembers(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(member)));
        when(permissionService.membersInRole(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(member)));
        when(permissionService.membersNotInRole(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(member)));
        when(permissionService.membersPostNotInRole(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(member)));
        when(permissionService.groupsInRole(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(member)));
        when(permissionService.groupsNotInRole(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(member)));
        when(permissionService.roleMemberCount(eq("role-1"), any())).thenReturn(1L);
        when(permissionService.rolesWithoutMember(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(role)));
        MockMvc roles = mvc(new RolesController(permissionService));
        MockMvc members = mvc(new RoleMemberController(permissionService));

        roles.perform(get("/permissions/roles/fetch?pageNumber=1&pageSize=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows[0].roleName").value("Administrators"));
        roles.perform(get("/permissions/roles/query?roleCode=admin"))
                .andExpect(status().isOk());
        roles.perform(get("/permissions/roles/get/role-1"))
                .andExpect(status().isOk());
        roles.perform(get("/permissions/roles/chain/role-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role.id").value("role-1"));
        roles.perform(get("/permissions/roles/effective?userId=user-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("role-1"));
        roles.perform(post("/permissions/roles/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(roleJson()))
                .andExpect(status().isOk());
        roles.perform(put("/permissions/roles/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(roleJson()))
                .andExpect(status().isOk());
        roles.perform(delete("/permissions/roles/delete?ids=role-1"))
                .andExpect(status().isOk());

        members.perform(get("/permissions/rolemembers/fetch?pageNumber=1&pageSize=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows[0].memberId").value("user-1"));
        members.perform(get("/permissions/rolemembers/memberInRole"))
                .andExpect(status().isOk());
        members.perform(get("/permissions/rolemembers/memberNotInRole"))
                .andExpect(status().isOk());
        members.perform(get("/permissions/rolemembers/memberPostNotInRole"))
                .andExpect(status().isOk());
        members.perform(get("/permissions/rolemembers/groupsInRole"))
                .andExpect(status().isOk());
        members.perform(get("/permissions/rolemembers/groupsNotInRole"))
                .andExpect(status().isOk());
        members.perform(get("/permissions/rolemembers/count?roleId=role-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(1));
        members.perform(get("/permissions/rolemembers/rolesNoMember"))
                .andExpect(status().isOk());
        members.perform(post("/permissions/rolemembers/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleId\":\"role-1\",\"roleName\":\"Administrators\","
                                + "\"memberId\":\"user-1\",\"memberName\":\"Alice\",\"type\":\"USER\"}"))
                .andExpect(status().isOk());
        members.perform(post("/permissions/rolemembers/addMember2Roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleId\":\"role-1\",\"roleName\":\"Administrators\",\"username\":\"alice\"}"))
                .andExpect(status().isOk());
        members.perform(delete("/permissions/rolemembers/delete?ids=member-1"))
                .andExpect(status().isOk());
    }

    @Test
    void fiveHistoryEndpointsReturnPagedViews() throws Exception {
        when(historyService.connectors(any(), any())).thenReturn(connectorPage());
        when(historyService.loginApps(any(), any())).thenReturn(loginAppsPage());
        when(historyService.logins(any(), any())).thenReturn(loginPageHistory());
        when(historyService.synchronizers(any(), any())).thenReturn(synchronizerPage());
        when(historyService.systemLogs(any(), any())).thenReturn(systemLogPage());
        MockMvc mvc = mvc(new HistoryController(historyService));

        mvc.perform(get("/historys/connectorHistory/fetch?pageNumber=1&pageSize=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records").value(1));
        mvc.perform(get("/historys/loginAppsHistory/fetch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows[0].appName").value("Portal"));
        mvc.perform(get("/historys/loginHistory/fetch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows[0].username").value("alice"));
        mvc.perform(get("/historys/synchronizerHistory/fetch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows[0].syncName").value("LDAP"));
        mvc.perform(get("/historys/systemLogs/fetch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows[0].topic").value("role"));
    }

    private MockMvc mvc(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ApiExceptionHandler("/problems"))
                .setCustomArgumentResolvers(currentUserResolver)
                .build();
    }

    private static AccessViews.AccessView sampleAccess() {
        return new AccessViews.AccessView(
                "access-1", "group-1", "Administrators", "app-1",
                "Portal", "inst-1", "BrainID", null);
    }

    private static PermissionViews.PermissionRoleView samplePermissionRole() {
        return new PermissionViews.PermissionRoleView(
                "permission-role-1", "app-1", "role-1", "resource-1",
                1, "admin-1", null, "inst-1", "BrainID");
    }

    private static PermissionViews.ResourceView sampleResource() {
        return new PermissionViews.ResourceView(
                "resource-1", "Orders", "MENU", null, null, "/orders",
                "READ", "orders:read", "app-1", "Portal", "app-1", "Portal",
                "1", null, "admin-1", new Date(), null, null,
                "inst-1", "BrainID");
    }

    private static String resourceJson() {
        return "{\"id\":\"resource-1\",\"resourceName\":\"Orders\","
                + "\"appId\":\"app-1\",\"status\":\"1\"}";
    }

    private static PermissionViews.RoleView sampleRole() {
        return new PermissionViews.RoleView(
                "role-1", "ROLE_ADMINISTRATORS", "Administrators",
                "STATIC", null, 0, null, 1, "app-1", List.of(),
                "admin-1", new Date(), null, null, "inst-1", "BrainID",
                null, "/role-1/");
    }

    private static String roleJson() {
        return "{\"id\":\"role-1\",\"roleCode\":\"ROLE_ADMINISTRATORS\","
                + "\"roleName\":\"Administrators\",\"status\":1,\"appId\":\"app-1\"}";
    }

    private static PermissionViews.RoleMemberView sampleRoleMember() {
        return new PermissionViews.RoleMemberView(
                "member-1", "role-1", "Administrators", "STATIC",
                "user-1", "Alice", "USER", "alice", "admin-1",
                "inst-1", "BrainID");
    }

    private static PageResult<SessionViews.HistoryLoginView> loginPage() {
        return new PageResult<>(1, 1, 1, 1, List.of(sampleLogin()));
    }

    private static SessionViews.HistoryLoginView sampleLogin() {
        return new SessionViews.HistoryLoginView(
                "login-1", "session-1", "user-1", "alice", "Alice",
                "LOCAL", null, "0", null, "127.0.0.1", null, null,
                null, null, "Chrome", "macOS", "Portal", new Date(),
                null, null, null, 1, "inst-1", "BrainID");
    }

    private static PageResult<HistoryViews.ConnectorHistory> connectorPage() {
        return new PageResult<>(1, 1, 1, 1, List.of(
                new HistoryViews.ConnectorHistory(
                        "history-1", "LDAP", "connector", "CREATE",
                        "user-1", "Alice", "object-1", "Object", null,
                        new Date(), "SUCCESS", null, null, "inst-1", "BrainID")));
    }

    private static PageResult<HistoryViews.LoginAppsHistory> loginAppsPage() {
        return new PageResult<>(1, 1, 1, 1, List.of(
                new HistoryViews.LoginAppsHistory(
                        "history-2", null, null, "session-1", "app-1",
                        "Portal", "user-1", "alice", "Alice", new Date(),
                        "inst-1", "BrainID")));
    }

    private static PageResult<HistoryViews.LoginHistory> loginPageHistory() {
        return new PageResult<>(1, 1, 1, 1, List.of(
                new HistoryViews.LoginHistory(
                        "login-1", "session-1", "user-1", "alice", "Alice",
                        "LOCAL", null, "0", null, "127.0.0.1", null, null,
                        null, null, "Chrome", "macOS", "Portal", new Date(),
                        null, null, null, "inst-1", "BrainID")));
    }

    private static PageResult<HistoryViews.SynchronizerHistory> synchronizerPage() {
        return new PageResult<>(1, 1, 1, 1, List.of(
                new HistoryViews.SynchronizerHistory(
                        "history-3", "sync-1", "session-1", "LDAP",
                        "object-1", "USER", "Alice", new Date(), "SUCCESS",
                        null, null, "inst-1", "BrainID")));
    }

    private static PageResult<HistoryViews.SystemLog> systemLogPage() {
        return new PageResult<>(1, 1, 1, 1, List.of(
                new HistoryViews.SystemLog(
                        "log-1", "role", "Role created", "CREATE", "SUCCESS",
                        "user-1", "alice", "Alice", new Date(), "{}",
                        null, null, "inst-1", "BrainID")));
    }

    private record CurrentUserResolver(UserInfo user)
            implements HandlerMethodArgumentResolver {

        @Override
        public boolean supportsParameter(MethodParameter parameter) {
            return parameter.hasParameterAnnotation(CurrentUser.class)
                    && parameter.getParameterType().equals(UserInfo.class);
        }

        @Override
        public Object resolveArgument(MethodParameter parameter,
                                      ModelAndViewContainer mavContainer,
                                      NativeWebRequest webRequest,
                                      WebDataBinderFactory binderFactory) {
            return user;
        }
    }
}
