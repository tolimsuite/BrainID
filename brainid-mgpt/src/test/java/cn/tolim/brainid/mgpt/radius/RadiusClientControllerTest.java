package cn.tolim.brainid.mgpt.radius;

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

class RadiusClientControllerTest {

    private RadiusClientApplicationService service;

    private MockMvc mockMvc;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        service = mock(RadiusClientApplicationService.class);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        mockMvc = MockMvcBuilders
                .standaloneSetup(new RadiusClientController(service))
                .setCustomArgumentResolvers(new CurrentUserResolver(currentUser))
                .build();
    }

    @Test
    void pagesClients() throws Exception {
        when(service.page(1, 10, currentUser)).thenReturn(new RadiusClientViews.ClientPage(
                1, 10, 1, List.of(view("client-1"))));

        mockMvc.perform(get("/radius/clients?page=1&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.rows[0].name").value("branch-vpn"))
                .andExpect(jsonPath("$.rows[0].secret").doesNotExist())
                .andExpect(jsonPath("$.rows[0].secretCiphertext").doesNotExist());
    }

    @Test
    void createsAClientWithAResourceLocation() throws Exception {
        when(service.create(any(), eq(currentUser))).thenReturn(view("client-1"));

        mockMvc.perform(request(POST, "/radius/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "branch-vpn",
                                  "cidr": "10.0.0.0/8",
                                  "secret": "shared-secret",
                                  "status": 1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/radius/clients/client-1"))
                .andExpect(jsonPath("$.id").value("client-1"))
                .andExpect(jsonPath("$.secret").doesNotExist());
    }

    @Test
    void rejectsABlankName() throws Exception {
        mockMvc.perform(request(POST, "/radius/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": " ",
                                  "cidr": "10.0.0.0/8",
                                  "secret": "shared-secret"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updatesAndDeletesAClient() throws Exception {
        when(service.update(eq("client-1"), any(), eq(currentUser))).thenReturn(view("client-1"));

        mockMvc.perform(put("/radius/clients/client-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "branch-vpn",
                                  "cidr": "10.0.0.0/8",
                                  "status": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("client-1"));
        mockMvc.perform(delete("/radius/clients/client-1"))
                .andExpect(status().isNoContent());
        verify(service).delete("client-1", currentUser);
    }

    private static RadiusClientViews.ClientView view(String id) {
        return new RadiusClientViews.ClientView(id, "inst-1", "branch-vpn", "10.0.0.0/8", 1,
                Instant.parse("2026-06-01T00:00:00Z"));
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