package cn.tolim.brainid.protocol.scim.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.protocol.scim.auth.ScimAuthenticator;
import cn.tolim.brainid.protocol.scim.auth.ScimCaller;
import cn.tolim.brainid.protocol.scim.config.ScimWebConfiguration;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ScimMetadataController.class)
@Import({ScimWebConfiguration.class, ScimErrorHandler.class, ScimMetadataController.class})
class ScimMetadataControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ScimAuthenticator authenticator;

    @BeforeEach
    void authenticate() {
        when(authenticator.authenticate(any(), any())).thenReturn(new ScimCaller(1L, 2L));
    }

    @Test
    void exposesServiceProviderConfig() throws Exception {
        mockMvc.perform(get(ApiVersion.path("scim/v2/ServiceProviderConfig"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schemas[0]")
                        .value("urn:ietf:params:scim:schemas:core:2.0:ServiceProviderConfig"))
                .andExpect(jsonPath("$.patch.supported").value(true))
                .andExpect(jsonPath("$.filter.supported").value(true))
                .andExpect(jsonPath("$.filter.maxResults").value(100))
                .andExpect(jsonPath("$.etag.supported").value(true))
                .andExpect(jsonPath("$.bulk.supported").value(false))
                .andExpect(jsonPath("$.authenticationSchemes[0].type").value("oauthbearertoken"));
    }

    @Test
    void exposesResourceTypes() throws Exception {
        mockMvc.perform(get(ApiVersion.path("scim/v2/ResourceTypes"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(2))
                .andExpect(jsonPath("$.Resources[0].id").value("User"))
                .andExpect(jsonPath("$.Resources[0].endpoint").value(ApiVersion.path("scim/v2/Users")))
                .andExpect(jsonPath("$.Resources[1].id").value("Group"))
                .andExpect(jsonPath("$.Resources[1].endpoint").value(ApiVersion.path("scim/v2/Groups")));
    }

    @Test
    void exposesSchemas() throws Exception {
        mockMvc.perform(get(ApiVersion.path("scim/v2/Schemas"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResults").value(2))
                .andExpect(jsonPath("$.Resources[0].id")
                        .value("urn:ietf:params:scim:schemas:core:2.0:User"))
                .andExpect(jsonPath("$.Resources[0].attributes[0].name").value("userName"))
                .andExpect(jsonPath("$.Resources[1].attributes[1].name").value("members"))
                .andExpect(jsonPath("$.Resources[1].attributes[1].multiValued").value(true));
    }

    @Test
    void requiresAuthenticationForMetadata() throws Exception {
        when(authenticator.authenticate(any(), any())).thenThrow(
                new UnauthorizedException(ScimErrorCodes.UNAUTHORIZED, "bearer token required"));

        mockMvc.perform(get(ApiVersion.path("scim/v2/ServiceProviderConfig")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.scimType").doesNotExist());
    }
}