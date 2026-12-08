package cn.tolim.brainid.communal.web.routing;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.web.config.WebConfiguration;
import cn.tolim.brainid.communal.web.error.ErrorProbeController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ErrorProbeController.class)
@Import({WebConfiguration.class, TestApiPrefixConfiguration.class})
class ApiPrefixRoutingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void servesHandlersUnderVersionedPrefix() throws Exception {
        mockMvc.perform(get(ApiVersion.path("probe/validation")))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("X-Request-Id", matchesPattern("[0-9a-f]{32}")))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void rejectsUnprefixedBusinessRouteWithProblemEnvelope() throws Exception {
        mockMvc.perform(get("/probe/validation"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("X-Request-Id", matchesPattern("[0-9a-f]{32}")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ROUTE_NOT_FOUND"))
                .andExpect(jsonPath("$.traceId").value(matchesPattern("[0-9a-f]{32}")));
    }

    @Test
    void passesContainerErrorRouteThrough() throws Exception {
        mockMvc.perform(get("/error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").doesNotExist());
    }
}