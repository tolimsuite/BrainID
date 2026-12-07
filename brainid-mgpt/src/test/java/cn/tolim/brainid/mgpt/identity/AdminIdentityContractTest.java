package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.mgpt.group.GroupApplicationService;
import cn.tolim.brainid.mgpt.group.GroupMemberApplicationService;
import cn.tolim.brainid.mgpt.group.GroupMemberQuery;
import cn.tolim.brainid.mgpt.group.GroupMemberView;
import cn.tolim.brainid.mgpt.group.GroupsController;
import cn.tolim.brainid.mgpt.group.GroupMembersController;
import cn.tolim.brainid.mgpt.organization.OrganizationApplicationService;
import cn.tolim.brainid.mgpt.organization.OrganizationQuery;
import cn.tolim.brainid.mgpt.organization.OrganizationView;
import cn.tolim.brainid.mgpt.organization.OrganizationsController;
import cn.tolim.brainid.mgpt.support.ApiExceptionHandler;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.tag.UserTagApplicationService;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminIdentityContractTest {

    private AccountApplicationService accounts;
    private UserApplicationService users;
    private OrganizationApplicationService organizations;
    private GroupApplicationService groups;
    private GroupMemberApplicationService groupMembers;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        accounts = mock(AccountApplicationService.class);
        users = mock(UserApplicationService.class);
        organizations = mock(OrganizationApplicationService.class);
        groups = mock(GroupApplicationService.class);
        groupMembers = mock(GroupMemberApplicationService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new AccountsController(accounts),
                        new UsersController(users,
                                mock(UserExportApplicationService.class),
                                mock(UserMergeApplicationService.class),
                                mock(UserImpersonationApplicationService.class),
                                mock(UserTagApplicationService.class)),
                        new OrganizationsController(organizations),
                        new GroupsController(groups),
                        new GroupMembersController(groupMembers))
                .setControllerAdvice(new ApiExceptionHandler("/problems"))
                .setCustomArgumentResolvers(new CurrentUserResolver())
                .build();
    }

    @Test
    void accountPagePreservesLegacyEnvelopeAndPaginationFields() throws Exception {
        AccountView account = new AccountView("a1", "u1", "alice", "Alice",
                "app1", "Portal", "alice@app", "secret", "manual", "s1",
                "strategy", 1, "inst1", "BrainID", null);
        when(accounts.fetch(any(AccountQuery.class), any(UserInfo.class)))
                .thenReturn(new PageResult<>(1, 1, 1, 1L, List.of(account)));

        mockMvc.perform(get("/accounts/fetch")
                        .param("pageNumber", "1")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.records").value(1))
                .andExpect(jsonPath("$.data.rows[0].id").value("a1"))
                .andExpect(jsonPath("$.data.rows[0].appName").value("Portal"));
    }

    @Test
    void userNotFoundUsesSafeProblemDetail() throws Exception {
        when(users.get(eq("missing"), any(UserInfo.class)))
                .thenThrow(new NotFoundException("USER_NOT_FOUND",
                        "User was not found: missing"));

        mockMvc.perform(get("/users/get/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("/problems/not_found"))
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(jsonPath("$.stackTrace").doesNotExist());
    }

    @Test
    void missingImportFileReturnsControlledValidationError() throws Exception {
        doThrow(new ValidationException("EXCEL_FILE_REQUIRED",
                "An Excel file is required"))
                .when(users).importUsers(any(UserImportForm.class), any(UserInfo.class));

        mockMvc.perform(multipart("/users/import"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EXCEL_FILE_REQUIRED"));
    }

    @Test
    void organizationTreeAndCreateUseTypedPayloads() throws Exception {
        OrganizationView organization = organization("org1", "Sales");
        when(organizations.tree(any(UserInfo.class)))
                .thenReturn(new cn.tolim.brainid.mgpt.organization.TreeAttributesView(
                        null, List.of(), 0));

        mockMvc.perform(get("/orgs/tree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.nodeCount").value(0));

        mockMvc.perform(post("/orgs/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":"org1","orgName":"Sales","status":1}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(organizations).create(any(OrganizationView.class), any(UserInfo.class));
    }

    @Test
    void groupAndMemberMutationsKeepLegacyAnyMethodMappings() throws Exception {
        mockMvc.perform(post("/access/groups/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":"g1","groupName":"All","category":"static"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        GroupMemberView member = new GroupMemberView("gm1", "g1", "All",
                "static", "u1", "Alice", "USER", "inst1", "BrainID",
                "alice", "USER", null, "Alice", null, null, null,
                "Alice", null, "Smith", 1, 0, "138", "a@example.test",
                null, null, "E1", null, null, null, null, null,
                null, null, 1, new Date());
        when(groupMembers.fetch(any(GroupMemberQuery.class), any(UserInfo.class)))
                .thenReturn(new PageResult<>(1, 1, 1, 1L, List.of(member)));

        mockMvc.perform(get("/access/groupmembers/fetch")
                        .param("groupId", "g1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows[0].memberId").value("u1"));

        mockMvc.perform(post("/access/groupmembers/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"groupId":"g1","memberId":"u1","memberName":"Alice"}
                                """))
                .andExpect(status().isOk());

        verify(groupMembers).addMembers(any(GroupMemberView.class), any(UserInfo.class));
    }

    @Test
    void groupQueryKeepsLegacyBusinessFailureEnvelope() throws Exception {
        when(groups.exists(any(), any(UserInfo.class))).thenReturn(false);

        mockMvc.perform(get("/access/groups/query"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(2))
                .andExpect(jsonPath("$.message").value("No groups found"));
    }

    @Test
    void userPasswordChangeAcceptsLegacyFieldNames() throws Exception {
        mockMvc.perform(put("/users/changePassword")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId":"u1",
                                  "oldPassword":"old",
                                  "password":"new",
                                  "confirmPassword":"new"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(users).changePassword(any(UserChangePasswordRequest.class), any(UserInfo.class));
    }

    private OrganizationView organization(String id, String name) {
        return new OrganizationView(id, id, name, name, null, null, null,
                "DEPT", null, null, 1, "0", null, null, null, null,
                null, null, null, null, null, null, null, 1,
                null, null, null, null, null, null, null, null, 1,
                "inst1", "BrainID", 0, null, null, null, null, null, null,
                null, null);
    }

    private static final class CurrentUserResolver
            implements HandlerMethodArgumentResolver {

        @Override
        public boolean supportsParameter(MethodParameter parameter) {
            return parameter.hasParameterAnnotation(CurrentUser.class)
                    && parameter.getParameterType().equals(UserInfo.class);
        }

        @Override
        public Object resolveArgument(MethodParameter parameter,
                                      ModelAndViewContainer container,
                                      NativeWebRequest request,
                                      WebDataBinderFactory binderFactory) {
            UserInfo user = new UserInfo();
            user.setId("admin");
            user.setUsername("admin");
            user.setDisplayName("Administrator");
            user.setInstId("inst1");
            return user;
        }
    }
}
