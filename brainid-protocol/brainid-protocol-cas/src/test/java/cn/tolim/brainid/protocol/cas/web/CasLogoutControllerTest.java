package cn.tolim.brainid.protocol.cas.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.cas.CasTestConfiguration;
import cn.tolim.brainid.protocol.cas.FakeCasSessionRevoker;
import cn.tolim.brainid.protocol.cas.config.CasWebConfiguration;
import cn.tolim.brainid.communal.web.error.ApiExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = CasLogoutController.class)
@Import({CasWebConfiguration.class, CasTestConfiguration.class, ApiExceptionHandler.class})
class CasLogoutControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FakeCasSessionRevoker revoker;

    @BeforeEach
    void setUp() {
        revoker.reset();
    }

    @Test
    void revokesSessionAndRedirectsToRegisteredService() throws Exception {
        revoker.setLoginId("42");

        mockMvc.perform(get(ApiVersion.path("cas/logout")).queryParam("service", CasTestConfiguration.OTHER_SERVICE_URL))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", CasTestConfiguration.OTHER_SERVICE_URL));
        assertThat(revoker.revocations()).isEqualTo(1);
    }

    @Test
    void returnsNoContentWithoutServiceOrDefault() throws Exception {
        mockMvc.perform(get(ApiVersion.path("cas/logout")))
                .andExpect(status().isNoContent());
        assertThat(revoker.revocations()).isEqualTo(1);
    }

    @Test
    void rejectsUnregisteredServiceAfterRevokingSession() throws Exception {
        mockMvc.perform(get(ApiVersion.path("cas/logout")).queryParam("service", "https://evil.example.com/home"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("PROTOCOL_REQUEST_INVALID"));
        assertThat(revoker.revocations()).isEqualTo(1);
    }
}