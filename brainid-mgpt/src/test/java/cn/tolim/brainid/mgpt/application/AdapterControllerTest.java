package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.support.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdapterControllerTest extends ApplicationContractTestSupport {

    private ApplicationManagementService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(ApplicationManagementService.class);
        mockMvc = mockMvc(new AdapterController(service));
    }

    @Test
    void exposesAllAdapterMappings() throws Exception {
        when(service.fetchAdapters(any())).thenReturn(
                new PageResult<>(1, 0, 0, 0, List.of()));
        when(service.hasAdapter(any())).thenReturn(true);
        when(service.getAdapter("adapter-1")).thenReturn(null);

        mockMvc.perform(get("/config/adapters/fetch").param("pageNumber", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records").value(0));
        mockMvc.perform(get("/config/adapters/query"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/config/adapters/get/adapter-1"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/config/adapters/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"adapter-1\",\"name\":\"Demo\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/config/adapters/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"adapter-1\",\"name\":\"Demo\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/config/adapters/delete").param("ids", "adapter-1"))
                .andExpect(status().isOk());
    }
}
