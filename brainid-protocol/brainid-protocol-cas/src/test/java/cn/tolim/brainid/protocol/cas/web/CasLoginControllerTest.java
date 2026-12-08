package cn.tolim.brainid.protocol.cas.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Pattern;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.cas.CasTestConfiguration;
import cn.tolim.brainid.protocol.cas.FakeCasSubjectResolver;
import cn.tolim.brainid.protocol.cas.config.CasWebConfiguration;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.communal.web.error.ApiExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = CasLoginController.class)
@Import({CasWebConfiguration.class, CasTestConfiguration.class, ApiExceptionHandler.class})
class CasLoginControllerTest {

    private static final String ENCODED_SERVICE = "https%3A%2F%2Fapp.example.com%2Fcallback%3Ftenant%3Dacme";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FakeCasSubjectResolver subjectResolver;

    @BeforeEach
    void setUp() {
        subjectResolver.clear();
    }

    @Test
    void redirectsToLoginPageWithServiceWhenUnauthenticated() throws Exception {
        mockMvc.perform(get(ApiVersion.path("cas/login")).queryParam("service", CasTestConfiguration.SERVICE_URL))
                .andExpect(status().isFound())
                .andExpect(header().string(
                        "Location", CasTestConfiguration.LOGIN_PAGE + "&service=" + ENCODED_SERVICE))
                .andExpect(header().string("Location", not(containsString("ticket="))));
    }

    @Test
    void redirectsToServiceWithTicketWhenAuthenticated() throws Exception {
        subjectResolver.setSubject(new ProtocolSubject(42L, "acme", "alice", "Alice"));

        mockMvc.perform(get(ApiVersion.path("cas/login")).queryParam("service", CasTestConfiguration.SERVICE_URL))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", matchesPattern(
                        Pattern.quote(CasTestConfiguration.SERVICE_URL) + "&ticket=ST-[A-Za-z0-9_-]{43}")));
    }

    @Test
    void rejectsMissingServiceParameter() throws Exception {
        mockMvc.perform(get(ApiVersion.path("cas/login")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("PROTOCOL_REQUEST_INVALID"));
    }

    @Test
    void rejectsServiceThatIsNotRegistered() throws Exception {
        mockMvc.perform(get(ApiVersion.path("cas/login")).queryParam("service", "https://evil.example.com/callback"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROTOCOL_REQUEST_INVALID"))
                .andExpect(jsonPath("$.detail").value("service is not registered"))
                .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void rejectsABlankService() throws Exception {
        mockMvc.perform(get(ApiVersion.path("cas/login")).queryParam("service", " "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROTOCOL_REQUEST_INVALID"))
                .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void rejectsAServiceWithAFragment() throws Exception {
        mockMvc.perform(get(ApiVersion.path("cas/login"))
                        .queryParam("service", CasTestConfiguration.SERVICE_URL + "#section"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROTOCOL_REQUEST_INVALID"));
    }

    @Test
    void rejectsAnOversizedService() throws Exception {
        mockMvc.perform(get(ApiVersion.path("cas/login"))
                        .queryParam("service", "https://app.example.com/" + "a".repeat(3000)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROTOCOL_REQUEST_INVALID"));
    }

    @Test
    void issuesNoTicketWithoutASession() throws Exception {
        mockMvc.perform(get(ApiVersion.path("cas/login")).queryParam("service", CasTestConfiguration.SERVICE_URL))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", not(containsString("ticket="))));
    }
}