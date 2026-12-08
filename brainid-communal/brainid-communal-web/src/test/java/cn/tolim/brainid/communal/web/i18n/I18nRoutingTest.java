package cn.tolim.brainid.communal.web.i18n;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(controllers = LocalizedProbeController.class)
@Import(I18nConfiguration.class)
class I18nRoutingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void resolvesChineseLocaleAndMessageFromAcceptLanguage() throws Exception {
        MvcResult result = mockMvc.perform(get("/probe/i18n")
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "zh-CN,zh;q=0.9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("zh-CN"))
                .andReturn();

        String body = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(body).contains("\"message\":\"\u8bf7\u6c42\u65e0\u6548\u3002\"");
    }

    @Test
    void resolvesDefaultEnglishLocaleForLanguageRange() throws Exception {
        mockMvc.perform(get("/probe/i18n")
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "en-US"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("en"))
                .andExpect(jsonPath("$.message").value("The request is invalid."));
    }

    @Test
    void usesDefaultLocaleForUnsupportedLanguage() throws Exception {
        mockMvc.perform(get("/probe/i18n")
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "fr-FR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("en"))
                .andExpect(jsonPath("$.message").value("The request is invalid."));
    }
}