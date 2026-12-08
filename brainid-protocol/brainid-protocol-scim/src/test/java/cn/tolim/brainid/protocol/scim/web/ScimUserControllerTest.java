package cn.tolim.brainid.protocol.scim.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.protocol.scim.auth.ScimAuthenticator;
import cn.tolim.brainid.protocol.scim.auth.ScimCaller;
import cn.tolim.brainid.protocol.scim.config.ScimWebConfiguration;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.domain.ScimUser;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import cn.tolim.brainid.protocol.scim.patch.ScimPatchParser;
import cn.tolim.brainid.protocol.scim.service.ScimUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ScimUserController.class)
@Import({ScimWebConfiguration.class, ScimErrorHandler.class, ScimMediaTypeAdvice.class,
        ScimUserController.class})
class ScimUserControllerTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final ScimCaller CALLER = new ScimCaller(1L, 2L);
    private static final String USERS_PATH = ApiVersion.path("scim/v2/Users");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ScimAuthenticator authenticator;

    @MockitoBean
    private ScimUserService users;

    @MockitoBean
    private ScimPatchParser patchParser;

    @BeforeEach
    void authenticate() {
        when(authenticator.authenticate(any(), any())).thenReturn(CALLER);
    }

    @Test
    void listsUsersWithScimPagingMetadata() throws Exception {
        ScimUser user = new ScimUser(42L, "alice", "Alice", true, "ext-1", 0, NOW, NOW);
        when(users.list(eq(CALLER), any(), any()))
                .thenReturn(new ScimPageResult<>(List.of(user), 3));

        mockMvc.perform(get(USERS_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .param("filter", "userName eq \"alice\"")
                        .param("startIndex", "2")
                        .param("count", "1"))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schemas[0]")
                        .value("urn:ietf:params:scim:api:messages:2.0:ListResponse"))
                .andExpect(jsonPath("$.totalResults").value(3))
                .andExpect(jsonPath("$.startIndex").value(2))
                .andExpect(jsonPath("$.itemsPerPage").value(1))
                .andExpect(jsonPath("$.Resources[0].id").value("42"))
                .andExpect(jsonPath("$.Resources[0].userName").value("alice"))
                .andExpect(jsonPath("$.Resources[0].meta.version").value("W/\"0\""));
    }

    @Test
    void createsUserWithLocationHeader() throws Exception {
        when(users.create(eq(CALLER), any()))
                .thenReturn(new ScimUser(42L, "alice", "Alice", true, null, 0, NOW, NOW));

        mockMvc.perform(post(USERS_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"alice\",\"displayName\":\"Alice\",\"active\":true}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, USERS_PATH + "/42"))
                .andExpect(header().string(HttpHeaders.ETAG, "W/\"0\""))
                .andExpect(content().contentType(ScimErrorHandler.SCIM_MEDIA_TYPE))
                .andExpect(jsonPath("$.schemas[0]").value("urn:ietf:params:scim:schemas:core:2.0:User"))
                .andExpect(jsonPath("$.id").value("42"))
                .andExpect(jsonPath("$.userName").value("alice"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.meta.resourceType").value("User"));
    }

    @Test
    void deletesUserWithoutBody() throws Exception {
        mockMvc.perform(delete(USERS_PATH + "/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andExpect(status().isNoContent());

        verify(users).delete(eq(CALLER), eq(42L), isNull());
    }

    @Test
    void returnsTheUserVersionAsEntityTag() throws Exception {
        when(users.get(CALLER, 42L))
                .thenReturn(new ScimUser(42L, "alice", "Alice", true, null, 5, NOW, NOW));

        mockMvc.perform(get(USERS_PATH + "/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "W/\"5\""))
                .andExpect(content().contentType(ScimErrorHandler.SCIM_MEDIA_TYPE))
                .andExpect(jsonPath("$.meta.version").value("W/\"5\""));
    }

    @Test
    void normalizesOutOfRangePagingParameters() throws Exception {
        when(users.list(eq(CALLER), any(), any())).thenReturn(ScimPageResult.empty());

        mockMvc.perform(get(USERS_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .param("startIndex", "0")
                        .param("count", "-5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startIndex").value(1))
                .andExpect(jsonPath("$.itemsPerPage").value(0))
                .andExpect(jsonPath("$.totalResults").value(0))
                .andExpect(jsonPath("$.Resources").isEmpty());

        org.mockito.ArgumentCaptor<ScimPage> page =
                org.mockito.ArgumentCaptor.forClass(ScimPage.class);
        verify(users).list(eq(CALLER), any(), page.capture());
        assertThat(page.getValue().startIndex()).isEqualTo(1);
        assertThat(page.getValue().count()).isZero();
    }

    @Test
    void rejectsWriteRequestsWithANonJsonContentType() throws Exception {
        mockMvc.perform(post(USERS_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("userName=alice"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentType(ScimErrorHandler.SCIM_MEDIA_TYPE))
                .andExpect(jsonPath("$.schemas[0]")
                        .value("urn:ietf:params:scim:api:messages:2.0:Error"))
                .andExpect(jsonPath("$.status").value("415"))
                .andExpect(jsonPath("$.scimType").doesNotExist());

        verify(users, never()).create(any(), any());
    }

    @Test
    void acceptsTheScimJsonContentTypeForWrites() throws Exception {
        when(users.create(eq(CALLER), any()))
                .thenReturn(new ScimUser(42L, "alice", "Alice", true, null, 0, NOW, NOW));

        mockMvc.perform(post(USERS_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .contentType(ScimErrorHandler.SCIM_MEDIA_TYPE)
                        .content("{\"userName\":\"alice\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userName").value("alice"));
    }

    @Test
    void mapsVersionMismatchToPreconditionFailed() throws Exception {
        when(users.replace(eq(CALLER), eq(42L), any(), eq(2)))
                .thenThrow(ScimException.preconditionFailed("version mismatch"));

        mockMvc.perform(put(USERS_PATH + "/42")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .header(HttpHeaders.IF_MATCH, "W/\"2\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userName\":\"alice\",\"active\":false}"))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.status").value("412"))
                .andExpect(jsonPath("$.scimType").doesNotExist())
                .andExpect(jsonPath("$.detail").value("version mismatch"));
    }

    @Test
    void mapsUnsupportedFilterToInvalidFilterError() throws Exception {
        mockMvc.perform(get(USERS_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .param("filter", "userName eq \"alice\" and active eq true"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.schemas[0]")
                        .value("urn:ietf:params:scim:api:messages:2.0:Error"))
                .andExpect(jsonPath("$.scimType").value("invalidFilter"))
                .andExpect(jsonPath("$.status").value("400"));

        verify(users, never()).list(any(), any(), any());
    }

    @Test
    void mapsMissingBearerTokenToUnauthorized() throws Exception {
        when(authenticator.authenticate(any(), any())).thenThrow(
                new UnauthorizedException(ScimErrorCodes.UNAUTHORIZED, "bearer token required"));

        mockMvc.perform(get(USERS_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.detail").value("bearer token required"))
                .andExpect(jsonPath("$.scimType").doesNotExist());
    }

    @Test
    void mapsMissingScimScopeToForbidden() throws Exception {
        when(authenticator.authenticate(any(), any())).thenThrow(
                new ForbiddenException(ScimErrorCodes.FORBIDDEN, "scope missing"));

        mockMvc.perform(get(USERS_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("scope missing"))
                .andExpect(jsonPath("$.scimType").doesNotExist());
    }

    @Test
    void mapsMissingTenantToInvalidValueError() throws Exception {
        when(authenticator.authenticate(any(), any())).thenThrow(
                ScimException.invalidValue("the tenant cannot be resolved"));

        mockMvc.perform(get(USERS_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.scimType").value("invalidValue"));
    }

    @Test
    void rejectsCreateRequestWithoutUserName() throws Exception {
        mockMvc.perform(post(USERS_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Alice\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.scimType").value("invalidValue"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("userName")));

        verify(users, never()).create(any(), any());
    }

    @Test
    void rejectsNonNumericUserId() throws Exception {
        mockMvc.perform(get(USERS_PATH + "/not-a-number")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.scimType").value("invalidValue"));
    }
}