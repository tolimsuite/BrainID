package cn.tolim.brainid.mgpt.upstream;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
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

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UpstreamOidcIdpControllerTest {

    private UpstreamOidcIdpApplicationService service;

    private MockMvc mockMvc;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        service = mock(UpstreamOidcIdpApplicationService.class);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        mockMvc = MockMvcBuilders
                .standaloneSetup(new UpstreamOidcIdpController(service))
                .setCustomArgumentResolvers(new CurrentUserResolver(currentUser))
                .build();
    }

    @Test
    void pagesIdentityProviders() throws Exception {
        when(service.page(1, 10, currentUser)).thenReturn(new UpstreamOidcViews.IdpPage(
                1, 10, 1, List.of(view("idp-1"))));

        mockMvc.perform(get("/upstream-idps/oidc?page=1&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.rows[0].issuer").value("https://idp.example.test"));
    }

    @Test
    void createsAnIdentityProviderWithAResourceLocation() throws Exception {
        when(service.create(any(), eq(currentUser))).thenReturn(view("idp-1"));

        mockMvc.perform(request(POST, "/upstream-idps/oidc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Corporate",
                                  "issuer": "https://idp.example.test",
                                  "clientId": "client-1",
                                  "clientSecret": "secret",
                                  "authorizationEndpoint": "https://idp.example.test/authorize",
                                  "tokenEndpoint": "https://idp.example.test/token",
                                  "jwksUri": "https://idp.example.test/jwks"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        "http://localhost/upstream-idps/oidc/idp-1"))
                .andExpect(jsonPath("$.id").value("idp-1"));
    }

    @Test
    void updatesAndDeletesAnIdentityProvider() throws Exception {
        when(service.update(eq("idp-1"), any(), eq(currentUser))).thenReturn(view("idp-1"));

        mockMvc.perform(put("/upstream-idps/oidc/idp-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Corporate",
                                  "issuer": "https://idp.example.test",
                                  "clientId": "client-1",
                                  "authorizationEndpoint": "https://idp.example.test/authorize",
                                  "tokenEndpoint": "https://idp.example.test/token",
                                  "jwksUri": "https://idp.example.test/jwks"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("idp-1"));
        mockMvc.perform(delete("/upstream-idps/oidc/idp-1"))
                .andExpect(status().isNoContent());
        verify(service).delete("idp-1", currentUser);
    }

    @Test
    void previewsDiscovery() throws Exception {
        when(service.discover(new UpstreamOidcViews.DiscoveryRequest(
                "https://idp.example.test"))).thenReturn(new UpstreamOidcViews.DiscoveryResult(
                "https://idp.example.test/authorize", "https://idp.example.test/token",
                null, "https://idp.example.test/jwks"));

        mockMvc.perform(request(POST, "/upstream-idps/oidc/discovery")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"issuer\":\"https://idp.example.test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jwksUri").value("https://idp.example.test/jwks"));
    }

    @Test
    void rejectsAnIssuerThatIsNotAnHttpUrl() throws Exception {
        mockMvc.perform(request(POST, "/upstream-idps/oidc/discovery")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"issuer\":\"not a url\"}"))
                .andExpect(status().isBadRequest());
    }

    private static UpstreamOidcViews.IdpView view(String id) {
        return new UpstreamOidcViews.IdpView(id, "Corporate", "https://idp.example.test",
                "client-1", "openid profile email", "https://idp.example.test/authorize",
                "https://idp.example.test/token", null, "https://idp.example.test/jwks",
                null, true, 1, "admin", Instant.parse("2026-06-01T00:00:00Z"));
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