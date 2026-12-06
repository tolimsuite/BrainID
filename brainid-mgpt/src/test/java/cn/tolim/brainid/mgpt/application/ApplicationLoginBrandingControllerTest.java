package cn.tolim.brainid.mgpt.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApplicationLoginBrandingControllerTest extends ApplicationContractTestSupport {

    private ApplicationLoginBrandingService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(ApplicationLoginBrandingService.class);
        mockMvc = mockMvc(new ApplicationLoginBrandingController(service));
    }

    @Test
    void getReturnsTheConfiguredBranding() throws Exception {
        when(service.get(eq("app-1"), any())).thenReturn(view());

        mockMvc.perform(get("/applications/app-1/login-branding"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.displayName").value("Portal"))
                .andExpect(jsonPath("$.data.primaryColor").value("#1f6feb"));
    }

    @Test
    void putPersistsTheBrandingDraft() throws Exception {
        when(service.save(eq("app-1"), any(), any())).thenReturn(view());

        mockMvc.perform(put("/applications/app-1/login-branding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName": "Portal",
                                  "logoUrl": "https://cdn.example.com/logo.svg",
                                  "backgroundColor": "#ffffff",
                                  "primaryColor": "#1f6feb",
                                  "footerText": "Powered by BrainID",
                                  "customCss": ".login-card { border-radius: 1.5rem; }"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.displayName").value("Portal"));
    }

    @Test
    void putRejectsFieldsBeyondTheColumnLimits() throws Exception {
        String tooLong = "a".repeat(101);

        mockMvc.perform(put("/applications/app-1/login-branding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        verifyNoInteractions(service);
    }

    private static ApplicationLoginBrandingViews.View view() {
        return new ApplicationLoginBrandingViews.View("app-1", "inst-1", "Portal",
                "https://cdn.example.com/logo.svg", "#ffffff", "#1f6feb",
                "Powered by BrainID", null, "admin",
                Instant.parse("2026-01-01T00:00:00Z"));
    }
}