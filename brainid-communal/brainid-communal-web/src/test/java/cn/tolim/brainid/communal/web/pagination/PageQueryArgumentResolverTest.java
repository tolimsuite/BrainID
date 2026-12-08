package cn.tolim.brainid.communal.web.pagination;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.web.config.WebConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = PagingProbeController.class)
@Import({WebConfiguration.class, TestPagingPrefixConfiguration.class})
class PageQueryArgumentResolverTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void appliesDefaultsWhenParametersAreMissing() throws Exception {
        mockMvc.perform(get(ApiVersion.path("probe/paging")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.offset").value(0));
    }

    @Test
    void bindsExplicitParameters() throws Exception {
        mockMvc.perform(get(ApiVersion.path("probe/paging"))
                        .param("page", "3")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(3))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.offset").value(20));
    }

    @Test
    void capsOversizedSize() throws Exception {
        mockMvc.perform(get(ApiVersion.path("probe/paging")).param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(200));
    }

    @Test
    void rejectsNonNumericPage() throws Exception {
        mockMvc.perform(get(ApiVersion.path("probe/paging")).param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void rejectsZeroPage() throws Exception {
        mockMvc.perform(get(ApiVersion.path("probe/paging")).param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void rejectsZeroSize() throws Exception {
        mockMvc.perform(get(ApiVersion.path("probe/paging")).param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }
}