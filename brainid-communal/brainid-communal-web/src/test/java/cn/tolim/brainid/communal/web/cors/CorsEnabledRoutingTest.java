package cn.tolim.brainid.communal.web.cors;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = CorsProbeController.class)
@Import(WebCorsConfiguration.class)
@TestPropertySource(properties = {
        "brainid.web.cors.allowed-origins=https://app.example.com",
        "brainid.web.cors.allowed-methods=GET,POST",
        "brainid.web.cors.allow-credentials=true",
        "brainid.web.cors.max-age=600"
})
class CorsEnabledRoutingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void answersPreflightRequestForConfiguredOrigin() throws Exception {
        mockMvc.perform(options(CORS_PROBE)
                        .header(HttpHeaders.ORIGIN, "https://app.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://app.example.com"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "600"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("GET")));
    }

    @Test
    void allowsConfiguredOriginOnSimpleRequest() throws Exception {
        mockMvc.perform(get(CORS_PROBE)
                        .header(HttpHeaders.ORIGIN, "https://app.example.com"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://app.example.com"));
    }

    @Test
    void rejectsUnlistedOrigin() throws Exception {
        mockMvc.perform(get(CORS_PROBE)
                        .header(HttpHeaders.ORIGIN, "https://evil.example.com"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    private static final String CORS_PROBE = "/probe/cors";
}