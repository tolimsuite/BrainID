package cn.tolim.brainid.communal.web.json;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ApiJsonProbeController.class)
@Import(ApiJsonConfiguration.class)
class ApiJsonRoutingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void appliesLongAndTimestampConventionsToApiResponses() throws Exception {
        mockMvc.perform(get("/probe/json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("9007199254740993"))
                .andExpect(jsonPath("$.count").value("42"))
                .andExpect(jsonPath("$.createdAt").value("2026-01-02T03:04:05Z"));
    }
}