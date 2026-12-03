package cn.tolim.brainid.mgpt.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApplicationDetailsControllersTest extends ApplicationContractTestSupport {

    private ApplicationDetailsService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(ApplicationDetailsService.class);
        when(service.initialize(any())).thenReturn(null);
        when(service.get(any(), any(), any())).thenReturn(null);
        mockMvc = mockMvc(
                new CasDetailsController(service),
                new FormBasedDetailsController(service),
                new JwtDetailsController(service),
                new OAuth20DetailsController(service),
                new TokenBasedDetailsController(service),
                new ExtendedApiDetailsController(service));
    }

    @Test
    void exposesCasMappings() throws Exception {
        verifyFamily("/apps/cas");
    }

    @Test
    void exposesFormMappings() throws Exception {
        verifyFamily("/apps/formbased");
    }

    @Test
    void exposesJwtMappings() throws Exception {
        verifyFamily("/apps/jwt");
    }

    @Test
    void exposesOauthMappings() throws Exception {
        verifyFamily("/apps/oauth20");
    }

    @Test
    void exposesTokenMappings() throws Exception {
        verifyFamily("/apps/tokenbased");
    }

    @Test
    void exposesBothExtendedApiAliases() throws Exception {
        verifyFamily("/apps/extendedapi");
        mockMvc.perform(get("/apps/extendapi/init"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    private void verifyFamily(String basePath) throws Exception {
        mockMvc.perform(get(basePath + "/init"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get(basePath + "/get/app-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(post(basePath + "/add").contentType(MediaType.APPLICATION_JSON)
                        .content(validDetailsJson()))
                .andExpect(status().isOk());
        mockMvc.perform(put(basePath + "/update").contentType(MediaType.APPLICATION_JSON)
                        .content(validDetailsJson()))
                .andExpect(status().isOk());
        mockMvc.perform(delete(basePath + "/delete").param("ids", "app-1"))
                .andExpect(status().isOk());
    }

    private String validDetailsJson() {
        return """
                {"id":"app-1","appName":"Demo","protocol":"CAS"}
                """;
    }
}
