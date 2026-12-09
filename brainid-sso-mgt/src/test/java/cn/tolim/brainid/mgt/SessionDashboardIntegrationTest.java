package cn.tolim.brainid.mgt;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class SessionDashboardIntegrationTest extends MgtIntegrationTestSupport {

    @Test
    void rejectsAnAnonymousCurrentSessionRequest() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("auth/sessions/current")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void logsInReadsAndRevokesTheSession() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", ApiVersion.path("auth/sessions/current")))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.session.tokenName").value("brainid-sso"))
                .andExpect(jsonPath("$.session.tokenValue").isNotEmpty())
                .andExpect(jsonPath("$.loginName").value(LOGIN_NAME))
                .andReturn();

        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("auth/sessions/current")).header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginId").value(Long.toString(this.accountId)))
                .andExpect(jsonPath("$.loginName").value(LOGIN_NAME));

        this.mockMvc.perform(delete(ApiVersion.path("auth/sessions/current")).header(tokenName, tokenValue))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("auth/sessions/current")).header(tokenName, tokenValue))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void returnsTheDashboardOverviewForAnAuthenticatedSession() throws Exception {
        Session login = login();

        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/overview"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("days", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts").isNotEmpty())
                .andExpect(jsonPath("$.todayLogins").isNotEmpty())
                .andExpect(jsonPath("$.trend.length()").value(7))
                .andExpect(jsonPath("$.trend[0].success").isNotEmpty())
                .andExpect(jsonPath("$.successRate").isNumber())
                .andExpect(jsonPath("$.loginMethods[0].method").value("PASSWORD"))
                .andExpect(jsonPath("$.recentLogins").isArray());
    }

    @Test
    void returnsTheSecurityOverviewForAnAuthenticatedSession() throws Exception {
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(
                                Map.of("loginName", LOGIN_NAME, "password", "wrong-password"))))
                .andExpect(status().isUnauthorized());

        Session login = login();

        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/security"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("days", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.failures").isNotEmpty())
                .andExpect(jsonPath("$.failureTrend.length()").value(7))
                .andExpect(jsonPath("$.failureReasons[0].reason").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.recentFailures").isArray());
    }

    @Test
    void rejectsAnonymousSecurityRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/security")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void rejectsAnonymousDashboardRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/overview")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void rejectsAMalformedLoginNameBeforeAuthentication() throws Exception {
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content("{\"loginName\":\"a\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }
}