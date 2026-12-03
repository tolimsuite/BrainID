package cn.tolim.brainid.mgpt.dashboard;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DashboardControllerTest {

    private DashboardApplicationService dashboardApplicationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        dashboardApplicationService = mock(DashboardApplicationService.class);
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        HandlerMethodArgumentResolver currentUserResolver =
                new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.hasParameterAnnotation(CurrentUser.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        return user;
                    }
                };
        mockMvc = MockMvcBuilders
                .standaloneSetup(new DashboardController(dashboardApplicationService))
                .setCustomArgumentResolvers(currentUserResolver)
                .build();
    }

    @Test
    void returnsTheManagementDashboardEnvelope() throws Exception {
        when(dashboardApplicationService.dashboard(any())).thenReturn(
                new DashboardViews.Dashboard(
                        "inst-1", 1, 2, 3, 4, 5, 6, 7, 8, 9,
                        List.of(), List.of(), List.of(), List.of(), List.of(),
                        List.of()));

        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.instId").value("inst-1"))
                .andExpect(jsonPath("$.data.totalGroups").value(9))
                .andExpect(jsonPath("$.data.reportMonth").isArray());
    }
}
