package cn.tolim.brainid.mgt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMemberEntity;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMemberEntity;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class UserDirectoryIntegrationTest extends MgtIntegrationTestSupport {

    @Test
    void managesTheOrganizationTreeOrderingFiltersAndExport() throws Exception {
        Session login = login();

        MvcResult rootCreated = this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "凉云网络科技总公司", "code", "ROOT", "status", "normal"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("ROOT"))
                .andExpect(jsonPath("$.effectiveStatus").value("normal"))
                .andReturn();
        long rootId = this.jsonMapper.readTree(rootCreated.getResponse().getContentAsString())
                .get("id").asLong();

        MvcResult childCreated = this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "parentId", rootId, "name", "开发部", "code", "DEV", "status", "inherit"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.effectiveStatus").value("normal"))
                .andReturn();
        long childId = this.jsonMapper.readTree(childCreated.getResponse().getContentAsString())
                .get("id").asLong();

        MvcResult secondRoot = this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "凉云北京分公司", "code", "BEIJING", "status", "normal"))))
                .andExpect(status().isCreated())
                .andReturn();
        long secondRootId = this.jsonMapper.readTree(secondRoot.getResponse().getContentAsString())
                .get("id").asLong();

        this.mockMvc.perform(get(ApiVersion.path("mgt/organizations"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.items[0].code").value("ROOT"))
                .andExpect(jsonPath("$.items[0].children[0].code").value("DEV"))
                .andExpect(jsonPath("$.items[1].code").value("BEIJING"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/organizations"))
                        .header(login.tokenName(), login.tokenValue())
                        .param("code", "DEV"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].code").value("ROOT"))
                .andExpect(jsonPath("$.items[0].children[0].code").value("DEV"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/organizations"))
                        .header(login.tokenName(), login.tokenValue())
                        .param("status", "inherit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].children[0].code").value("DEV"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/organizations/" + childId))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "开发部", "code", "DEV", "status", "disabled"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("disabled"))
                .andExpect(jsonPath("$.effectiveStatus").value("disabled"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/organizations/order"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "orderedIds", java.util.List.of(secondRootId, rootId)))))
                .andExpect(status().isNoContent());

        MvcResult exported = this.mockMvc.perform(get(ApiVersion.path("mgt/organizations/export"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andReturn();
        String csv = exported.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains("组织名称,组织编码,状态", "DEV", "停用");

        this.mockMvc.perform(post(ApiVersion.path("mgt/organizations/batch-delete"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(rootId, secondRootId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(3));

        this.mockMvc.perform(get(ApiVersion.path("mgt/organizations"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "非法状态", "code", "BAD", "status", "paused"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void managesUsersWithFiltersOrganizationAndBatchActions() throws Exception {
        Session login = login();

        MvcResult organization = this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "用户测试组织", "code", "USERS-ORG", "status", "normal"))))
                .andExpect(status().isCreated())
                .andReturn();
        long organizationId = this.jsonMapper
                .readTree(organization.getResponse().getContentAsString()).get("id").asLong();

        String userPassword = "manager-demo-password";
        MvcResult created = this.mockMvc.perform(post(ApiVersion.path("mgt/users"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "loginName", "managed-user",
                                "displayName", "托管用户",
                                "password", userPassword))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.loginName").value("managed-user"))
                .andExpect(jsonPath("$.source").value("backend"))
                .andReturn();
        long userId = this.jsonMapper.readTree(created.getResponse().getContentAsString())
                .get("id").asLong();

        OrganizationMemberEntity member = new OrganizationMemberEntity();
        member.setOrganizationId(organizationId);
        member.setAccountId(userId);
        this.organizationMembers.insert(member);

        this.mockMvc.perform(get(ApiVersion.path("mgt/users"))
                        .header(login.tokenName(), login.tokenValue())
                        .param("name", "托管"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(Long.toString(userId)))
                .andExpect(jsonPath("$.items[0].organizations[0]").value("用户测试组织"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users"))
                        .header(login.tokenName(), login.tokenValue())
                        .param("organizationId", Long.toString(organizationId))
                        .param("departmentScope", "subtree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users"))
                        .header(login.tokenName(), login.tokenValue())
                        .param("source", "sync"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users/" + userId))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginName").value("managed-user"))
                .andExpect(jsonPath("$.organizations[0]").value("用户测试组织"))
                .andExpect(jsonPath("$.loginCount").value("0"));

        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "loginName", "managed-user", "password", userPassword))))
                .andExpect(status().isCreated());

        this.mockMvc.perform(get(ApiVersion.path("mgt/users/" + userId))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginCount").value("1"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/users/" + userId))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "displayName", "托管用户改名"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("托管用户改名"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/users/" + userId + "/password"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "password", "manager-demo-password-2"))))
                .andExpect(status().isNoContent());

        MvcResult exported = this.mockMvc.perform(get(ApiVersion.path("mgt/users/export"))
                        .header(login.tokenName(), login.tokenValue())
                        .param("name", "托管"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(exported.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("用户ID,登录名,用户名称", "managed-user", "用户测试组织");

        this.mockMvc.perform(post(ApiVersion.path("mgt/users/logout-sessions"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(userId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts").value("1"));

        this.mockMvc.perform(delete(ApiVersion.path("mgt/users/" + userId))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("mgt/users"))
                        .header(login.tokenName(), login.tokenValue())
                        .param("name", "托管"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users/recycle-bin"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(Long.toString(userId)));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users/" + userId))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginName").value("managed-user"));

        this.mockMvc.perform(post(ApiVersion.path("mgt/users/" + userId + "/restore"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("1"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users"))
                        .header(login.tokenName(), login.tokenValue())
                        .param("name", "托管"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));

        this.mockMvc.perform(delete(ApiVersion.path("mgt/users/" + userId))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(post(ApiVersion.path("mgt/users/" + userId + "/purge"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("1"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users/recycle-bin"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(delete(ApiVersion.path("mgt/organizations/" + organizationId))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isNoContent());
    }

    @Test
    void managesUserGroupsWithMembershipOrderingAndExport() throws Exception {
        Session login = login();

        MvcResult first = this.mockMvc.perform(post(ApiVersion.path("mgt/user-groups"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "项目攻坚组", "code", "GROUP-A", "status", "normal"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("GROUP-A"))
                .andReturn();
        long firstId = this.jsonMapper.readTree(first.getResponse().getContentAsString())
                .get("id").asLong();

        MvcResult second = this.mockMvc.perform(post(ApiVersion.path("mgt/user-groups"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "停用组", "code", "GROUP-B", "status", "disabled"))))
                .andExpect(status().isCreated())
                .andReturn();
        long secondId = this.jsonMapper.readTree(second.getResponse().getContentAsString())
                .get("id").asLong();

        long memberId = this.accounts.findAccountByLoginName(LoginName.of("group-member"))
                .orElseGet(() -> this.accounts.createAccount(LoginName.of("group-member"), "群组成员"))
                .id();
        UserGroupMemberEntity membership = new UserGroupMemberEntity();
        membership.setGroupId(firstId);
        membership.setAccountId(memberId);
        this.userGroupMembers.insert(membership);

        this.mockMvc.perform(get(ApiVersion.path("mgt/user-groups"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].code").value("GROUP-A"))
                .andExpect(jsonPath("$.items[0].memberCount").value("1"))
                .andExpect(jsonPath("$.items[1].code").value("GROUP-B"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/user-groups"))
                        .header(login.tokenName(), login.tokenValue())
                        .param("status", "disabled"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].code").value("GROUP-B"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/user-groups/" + firstId))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value("1"))
                .andExpect(jsonPath("$.members[0].loginName").value("group-member"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/user-groups/order"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "orderedIds", java.util.List.of(secondId, firstId)))))
                .andExpect(status().isNoContent());

        MvcResult exported = this.mockMvc.perform(get(ApiVersion.path("mgt/user-groups/export"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(exported.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("组名称,组编码,状态", "GROUP-A", "停用");

        this.mockMvc.perform(post(ApiVersion.path("mgt/user-groups/logout-sessions"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(firstId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts").value("1"));

        this.mockMvc.perform(post(ApiVersion.path("mgt/user-groups/batch-delete"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(firstId, secondId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("2"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/user-groups"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }
}