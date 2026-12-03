package cn.tolim.brainid.mgpt.application;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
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

class Saml20DetailsControllerTest extends ApplicationContractTestSupport {

    @Test
    void servesManagementDetailsWhenSamlIsEnabled() throws Exception {
        SamlApplicationService service = mock(SamlApplicationService.class);
        when(service.initialize()).thenReturn(null);
        when(service.get(eq("app-1"), any())).thenReturn(null);
        MockMvc mockMvc = mockMvc(new SAML20DetailsController(service));

        mockMvc.perform(get("/apps/saml20/init"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/apps/saml20/get/app-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(post("/apps/saml20/add")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(validSamlJson()))
                .andExpect(status().isOk());
        mockMvc.perform(put("/apps/saml20/update")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(validSamlJson()))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/apps/saml20/delete").param("ids", "app-1"))
                .andExpect(status().isOk());
    }

    private String validSamlJson() {
        return """
                {"id":"app-1","appName":"Demo","protocol":"SAML_v2.0"}
                """;
    }

    @Test
    void controllerIsConditionalOnSamlEnabled() {
        new ApplicationContextRunner()
                .withUserConfiguration(SamlControllerScan.class)
                .withBean(SamlApplicationService.class, () -> mock(SamlApplicationService.class))
                .withPropertyValues("brainid.saml.v20.enabled=false")
                .run(context -> assertThat(context)
                        .doesNotHaveBean(SAML20DetailsController.class));

        new ApplicationContextRunner()
                .withUserConfiguration(SamlControllerScan.class)
                .withBean(SamlApplicationService.class, () -> mock(SamlApplicationService.class))
                .withPropertyValues("brainid.saml.v20.enabled=true")
                .run(context -> assertThat(context)
                        .hasSingleBean(SAML20DetailsController.class));
    }

    @Configuration(proxyBeanMethods = false)
    @ComponentScan(
            basePackageClasses = SAML20DetailsController.class,
            useDefaultFilters = false,
            includeFilters = @ComponentScan.Filter(
                    type = FilterType.ASSIGNABLE_TYPE,
                    classes = SAML20DetailsController.class))
    static class SamlControllerScan {
    }
}
