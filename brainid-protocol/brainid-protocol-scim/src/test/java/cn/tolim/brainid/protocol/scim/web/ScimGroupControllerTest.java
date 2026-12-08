package cn.tolim.brainid.protocol.scim.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.scim.auth.ScimAuthenticator;
import cn.tolim.brainid.protocol.scim.auth.ScimCaller;
import cn.tolim.brainid.protocol.scim.config.ScimWebConfiguration;
import cn.tolim.brainid.protocol.scim.domain.ScimGroup;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupMember;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOp;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOperation;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchTarget;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchValue;
import cn.tolim.brainid.protocol.scim.patch.ScimPatchParser;
import cn.tolim.brainid.protocol.scim.service.ScimGroupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ScimGroupController.class)
@Import({ScimWebConfiguration.class, ScimErrorHandler.class, ScimMediaTypeAdvice.class,
        ScimGroupController.class})
class ScimGroupControllerTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final ScimCaller CALLER = new ScimCaller(1L, 2L);
    private static final String GROUPS_PATH = ApiVersion.path("scim/v2/Groups");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ScimAuthenticator authenticator;

    @MockitoBean
    private ScimGroupService groups;

    @MockitoBean
    private ScimPatchParser patchParser;

    @BeforeEach
    void authenticate() {
        when(authenticator.authenticate(any(), any())).thenReturn(CALLER);
    }

    @Test
    void createsGroupWithMembers() throws Exception {
        when(groups.create(eq(CALLER), any())).thenReturn(new ScimGroup(
                7L,
                "Engineering",
                List.of(new ScimGroupMember(42L, "Alice"), new ScimGroupMember(43L, "Bob")),
                0,
                NOW,
                NOW));

        mockMvc.perform(post(GROUPS_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Engineering\",\"members\":[{\"value\":\"42\"},{\"value\":\"43\"}]}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, GROUPS_PATH + "/7"))
                .andExpect(header().string(HttpHeaders.ETAG, "W/\"0\""))
                .andExpect(content().contentType(ScimErrorHandler.SCIM_MEDIA_TYPE))
                .andExpect(jsonPath("$.schemas[0]").value("urn:ietf:params:scim:schemas:core:2.0:Group"))
                .andExpect(jsonPath("$.id").value("7"))
                .andExpect(jsonPath("$.displayName").value("Engineering"))
                .andExpect(jsonPath("$.members[0].value").value("42"))
                .andExpect(jsonPath("$.members[0].display").value("Alice"))
                .andExpect(jsonPath("$.members[0].type").value("User"))
                .andExpect(jsonPath("$.meta.resourceType").value("Group"));
    }

    @Test
    void patchesGroupWithParsedOperations() throws Exception {
        List<ScimPatchOperation> operations = List.of(new ScimPatchOperation(
                ScimPatchOp.ADD, ScimPatchTarget.MEMBERS, new ScimPatchValue.MemberValues(List.of("42"))));
        when(patchParser.parse(any())).thenReturn(operations);
        when(groups.patch(eq(CALLER), eq(7L), eq(operations), isNull())).thenReturn(new ScimGroup(
                7L, "Engineering", List.of(new ScimGroupMember(42L, "Alice")), 1, NOW, NOW));

        mockMvc.perform(patch(GROUPS_PATH + "/7")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"schemas\":[\"urn:ietf:params:scim:api:messages:2.0:PatchOp\"],"
                                + "\"Operations\":[{\"op\":\"add\",\"path\":\"members\","
                                + "\"value\":[{\"value\":\"42\"}]}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Engineering"))
                .andExpect(jsonPath("$.members[0].value").value("42"))
                .andExpect(jsonPath("$.meta.version").value("W/\"1\""));
    }

    @Test
    void deletesGroupWithoutBody() throws Exception {
        mockMvc.perform(delete(GROUPS_PATH + "/7")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andExpect(status().isNoContent());

        verify(groups).delete(eq(CALLER), eq(7L), isNull());
    }

    @Test
    void listsGroupsWithPagingMetadata() throws Exception {
        when(groups.list(eq(CALLER), any(), any())).thenReturn(
                new ScimPageResult<>(
                        List.of(new ScimGroup(7L, "Engineering", List.of(), 0, NOW, NOW)), 1));

        mockMvc.perform(get(GROUPS_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .param("filter", "displayName co \"eng\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(1))
                .andExpect(jsonPath("$.Resources[0].displayName").value("Engineering"));
    }

    @Test
    void returnsTheGroupVersionAsEntityTag() throws Exception {
        when(groups.get(CALLER, 7L)).thenReturn(
                new ScimGroup(7L, "Engineering", List.of(), 4, NOW, NOW));

        mockMvc.perform(get(GROUPS_PATH + "/7")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "W/\"4\""))
                .andExpect(content().contentType(ScimErrorHandler.SCIM_MEDIA_TYPE))
                .andExpect(jsonPath("$.meta.version").value("W/\"4\""));
    }

    @Test
    void rejectsWriteRequestsWithANonJsonContentType() throws Exception {
        mockMvc.perform(patch(GROUPS_PATH + "/7")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .contentType(MediaType.APPLICATION_XML)
                        .content("<patch/>"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value("415"))
                .andExpect(jsonPath("$.scimType").doesNotExist());
    }

    @Test
    void rejectsNonNumericMemberId() throws Exception {
        mockMvc.perform(post(GROUPS_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Engineering\",\"members\":[{\"value\":\"alice\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.scimType").value("invalidValue"));
    }
}