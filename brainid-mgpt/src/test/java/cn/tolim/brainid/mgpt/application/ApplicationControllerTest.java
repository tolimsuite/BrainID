package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApplicationControllerTest extends ApplicationContractTestSupport {

    private ApplicationManagementService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(ApplicationManagementService.class);
        mockMvc = mockMvc(new ApplicationController(service));
    }

    @Test
    void exposesInitializationAndReadMappings() throws Exception {
        when(service.initialize()).thenReturn(null);
        when(service.fetch(any(), any())).thenReturn(new PageResult<>(1, 0, 0, 0, List.of()));
        when(service.hasApplication(any(), any())).thenReturn(true);
        when(service.get(eq("app-1"), any(UserInfo.class))).thenReturn(null);

        mockMvc.perform(get("/apps/init"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/apps/fetch")
                        .param("pageNumber", "1")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPage").value(0));
        mockMvc.perform(get("/apps/query").param("appName", "demo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/apps/get/app-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void exposesWriteAndSecretMappings() throws Exception {
        when(service.generateSecret("aes", "app-1")).thenReturn("secret");

        mockMvc.perform(post("/apps/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validApplicationJson()))
                .andExpect(status().isOk());
        mockMvc.perform(put("/apps/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validApplicationJson()))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/apps/delete").param("ids", "app-1"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/apps/updateExtendAttr")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validApplicationJson()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/apps/generate/secret/aes").param("id", "app-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("secret"));
    }

    @Test
    void serviceNotFoundBecomesSafeProblemDetail() throws Exception {
        when(service.get(eq("missing"), any(UserInfo.class)))
                .thenThrow(new NotFoundException("APPLICATION_NOT_FOUND",
                        "Application not found: missing"));

        mockMvc.perform(get("/apps/get/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("APPLICATION_NOT_FOUND"));
    }

    @Test
    void updatesApplicationAccessMode() throws Exception {
        when(service.updateAccessMode(eq("app-1"), eq(AccessMode.RESTRICTED),
                any(UserInfo.class))).thenReturn(
                new ApplicationAccessModeResponse("app-1", AccessMode.RESTRICTED));

        mockMvc.perform(put("/apps/app-1/access-mode")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"RESTRICTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.appId").value("app-1"))
                .andExpect(jsonPath("$.accessMode").value("RESTRICTED"));
    }

    private String validApplicationJson() {
        return """
                {"id":"app-1","appName":"Demo","protocol":"Basic"}
                """;
    }
}
