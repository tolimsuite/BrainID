package cn.tolim.brainid.mgpt.login;

import cn.tolim.brainid.mgpt.config.InstitutionView;
import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LoginControllerTest {

    private LoginApplicationService loginApplicationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        loginApplicationService = mock(LoginApplicationService.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new LoginController(loginApplicationService))
                .build();
    }

    @Test
    void exposesLoginOptionsWithoutAuthentication() throws Exception {
        when(loginApplicationService.options()).thenReturn(ApiEnvelope.success(
                new LoginViews.LoginOptions(
                        new InstitutionView("inst-1", "BrainID", "BrainID", null,
                                null, null, null, null, null, null, null,
                                null, null, null, null, null, null, null,
                                null, null, null),
                        "ARITHMETIC",
                        "state-token")));

        mockMvc.perform(get("/login/get"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.inst.id").value("inst-1"))
                .andExpect(jsonPath("$.data.captcha").value("ARITHMETIC"))
                .andExpect(jsonPath("$.data.state").value("state-token"));
    }

    @Test
    void keepsLegacyTokenFieldNames() throws Exception {
        when(loginApplicationService.signIn(any())).thenReturn(ApiEnvelope.success(
                new LoginViews.AuthToken(
                        0, "ticket-1", "Bearer", "access-token",
                        "refresh-token", 1800, "false", "user-1",
                        "alice", "alice", "Alice", "alice@example.test",
                        "inst-1", "BrainID", 0, List.of("ROLE_ADMINISTRATORS"))));

        mockMvc.perform(post("/login/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "alice",
                                  "password": "secret",
                                  "state": "state-token",
                                  "authType": "normal"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").value("access-token"))
                .andExpect(jsonPath("$.data.refresh_token").value("refresh-token"))
                .andExpect(jsonPath("$.data.expired").value(1800));
    }

    @Test
    void returnsLegacyFailureEnvelopeForRejectedSignIn() throws Exception {
        when(loginApplicationService.signIn(any()))
                .thenReturn(ApiEnvelope.failure("Invalid credentials"));

        mockMvc.perform(post("/login/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "alice",
                                  "password": "bad",
                                  "state": "state-token",
                                  "authType": "normal"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(2))
                .andExpect(jsonPath("$.message").value("Invalid credentials"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }
}
