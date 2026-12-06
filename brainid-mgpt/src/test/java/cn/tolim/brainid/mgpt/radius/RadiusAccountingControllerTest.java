package cn.tolim.brainid.mgpt.radius;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RadiusAccountingControllerTest {

    private RadiusAccountingApplicationService service;

    private MockMvc mockMvc;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        service = mock(RadiusAccountingApplicationService.class);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        mockMvc = MockMvcBuilders
                .standaloneSetup(new RadiusAccountingController(service))
                .setCustomArgumentResolvers(new CurrentUserResolver(currentUser))
                .build();
    }

    @Test
    void pagesAccountingEventsWithFilters() throws Exception {
        when(service.page(1, 10, "sess-1", "alice", "10.0.0.1", "start",
                "2026-02-01T00:00:00Z", "2026-03-01T00:00:00Z", currentUser))
                .thenReturn(new RadiusAccountingViews.AccountingPage(1, 10, 1,
                        List.of(record())));

        mockMvc.perform(get("/radius/accounting")
                        .param("sessionId", "sess-1")
                        .param("username", "alice")
                        .param("nasIp", "10.0.0.1")
                        .param("status", "start")
                        .param("from", "2026-02-01T00:00:00Z")
                        .param("to", "2026-03-01T00:00:00Z")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.rows[0].sessionId").value("sess-1"))
                .andExpect(jsonPath("$.rows[0].inputOctets").value(1024));
        verify(service).page(1, 10, "sess-1", "alice", "10.0.0.1", "start",
                "2026-02-01T00:00:00Z", "2026-03-01T00:00:00Z", currentUser);
    }

    private static RadiusAccountingViews.AccountingView record() {
        return new RadiusAccountingViews.AccountingView("accounting-1", "sess-1", "alice",
                "10.0.0.1", 7, "start", 1024L, 2048L, 60L,
                Instant.parse("2026-02-10T00:00:00Z"), Instant.parse("2026-02-10T00:00:01Z"));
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