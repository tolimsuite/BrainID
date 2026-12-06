package cn.tolim.brainid.mgpt.identityprovider;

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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IdentityProviderConfigControllerTest {

    private IdentityProviderConfigApplicationService service;

    private MockMvc mockMvc;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        service = mock(IdentityProviderConfigApplicationService.class);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        mockMvc = MockMvcBuilders
                .standaloneSetup(new IdentityProviderConfigController(service))
                .setCustomArgumentResolvers(new CurrentUserResolver(currentUser))
                .build();
    }

    @Test
    void pagesConfigurationsWithoutExposingTheApiKey() throws Exception {
        when(service.page(1, 10, currentUser)).thenReturn(new IdentityProviderViews.ConfigPage(
                1, 10, 1, List.of(view())));

        mockMvc.perform(get("/identity-providers?page=1&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.rows[0].type").value("face"))
                .andExpect(jsonPath("$.rows[0].apiKeyConfigured").value(true))
                .andExpect(jsonPath("$.rows[0].apiKey").doesNotExist())
                .andExpect(jsonPath("$.rows[0].apiKeyCiphertext").doesNotExist());
    }

    @Test
    void savesAConfigurationForTheTypePath() throws Exception {
        when(service.save(eq("face"), any(), eq(currentUser))).thenReturn(view());

        mockMvc.perform(put("/identity-providers/face")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "endpoint": "https://face.example.test/verify",
                                  "apiKey": "",
                                  "timeoutSeconds": 9,
                                  "status": 1
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("config-1"))
                .andExpect(jsonPath("$.type").value("face"))
                .andExpect(jsonPath("$.apiKeyConfigured").value(true));
    }

    @Test
    void rejectsAnEndpointThatIsNotHttp() throws Exception {
        mockMvc.perform(put("/identity-providers/face")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "endpoint": "ftp://face.example.test/verify"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsATimeoutOutsideTheAllowedRange() throws Exception {
        mockMvc.perform(put("/identity-providers/idv")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "endpoint": "https://idv.example.test/v1/",
                                  "timeoutSeconds": 61
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    private static IdentityProviderViews.ConfigView view() {
        return new IdentityProviderViews.ConfigView("config-1", "face",
                "https://face.example.test/verify", true, 9, 1,
                Instant.parse("2026-06-01T00:00:00Z"), null);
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