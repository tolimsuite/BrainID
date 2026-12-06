package cn.tolim.brainid.mgpt.keys;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SigningKeysControllerTest {

    private SigningKeysApplicationService service;

    private MockMvc mockMvc;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        service = mock(SigningKeysApplicationService.class);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        mockMvc = MockMvcBuilders
                .standaloneSetup(new SigningKeysController(service))
                .setCustomArgumentResolvers(new CurrentUserResolver(currentUser))
                .build();
    }

    @Test
    void pagesSigningKeys() throws Exception {
        when(service.page(1, 10, currentUser)).thenReturn(new PageResult<>(1, 1, 1, 1,
                List.of(view("key-1"))));

        mockMvc.perform(get("/signing-keys?page=1&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records").value(1))
                .andExpect(jsonPath("$.rows[0].status").value("active"))
                .andExpect(jsonPath("$.rows[0].privateKeyCiphertext").doesNotExist());
    }

    @Test
    void generatesAKeyWithAResourceLocation() throws Exception {
        when(service.generate(any(), eq(currentUser))).thenReturn(view("key-1"));

        mockMvc.perform(request(POST, "/signing-keys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "oauth-primary",
                                  "purpose": "oauth",
                                  "algorithm": "RS256"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/signing-keys/key-1"))
                .andExpect(jsonPath("$.id").value("key-1"))
                .andExpect(jsonPath("$.fingerprint").value("thumb"));
    }

    @Test
    void rejectsAGenerateRequestWithoutAName() throws Exception {
        mockMvc.perform(request(POST, "/signing-keys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "purpose": "oauth",
                                  "algorithm": "RS256"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void activatesAndRetiresAKey() throws Exception {
        when(service.activate("key-1", currentUser)).thenReturn(view("key-1"));
        when(service.retire("key-1", currentUser)).thenReturn(view("key-1"));

        mockMvc.perform(request(POST, "/signing-keys/key-1/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("key-1"));
        mockMvc.perform(request(POST, "/signing-keys/key-1/retire"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("key-1"));
        verify(service).activate("key-1", currentUser);
        verify(service).retire("key-1", currentUser);
    }

    @Test
    void rotatesTheActiveKey() throws Exception {
        when(service.rotate(any(), eq(currentUser))).thenReturn(view("key-2"));

        mockMvc.perform(request(POST, "/signing-keys/rotate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"purpose\":\"oauth\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        "/apis/brainid.tolim.cn/v1alpha1/signing-keys/key-2"))
                .andExpect(jsonPath("$.id").value("key-2"));
    }

    @Test
    void deletesAKey() throws Exception {
        mockMvc.perform(delete("/signing-keys/key-1"))
                .andExpect(status().isNoContent());
        verify(service).delete("key-1", currentUser);
    }

    @Test
    void servesThePublicJwks() throws Exception {
        when(service.jwks("oauth", currentUser)).thenReturn(new SigningKeyViews.Jwks(
                List.of(new SigningKeyViews.Jwk("RSA", "sig", "key-1", "RS256", null, "n",
                        "AQAB", null, null, "thumb"))));

        mockMvc.perform(get("/signing-keys/jwks?purpose=oauth"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kid").value("key-1"))
                .andExpect(jsonPath("$.keys[0].n").value("n"))
                .andExpect(jsonPath("$.keys[0].crv").doesNotExist())
                .andExpect(jsonPath("$.keys[0].fingerprint").value("thumb"));
    }

    private static SigningKeyViews.SigningKeyView view(String id) {
        return new SigningKeyViews.SigningKeyView(id, "oauth-primary", "oauth", "RS256",
                "-----BEGIN PUBLIC KEY-----", "thumb", "active", "admin",
                Instant.parse("2026-06-01T00:00:00Z"), Instant.parse("2026-06-01T00:00:00Z"),
                null);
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