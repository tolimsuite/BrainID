package cn.tolim.brainid.mgpt;

import cn.tolim.brainid.communal.authentication.social.service.SocialSignOnProviderService;
import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("api-docs")
@SpringBootTest(classes = MGPTApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc(addFilters = false)
class ApiDocsGenerationTest {

    static final String OUTPUT_PROPERTY = "brainid.api-docs.output";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SocialSignOnProviderService socialSignOnProviderService;

    @MockitoBean
    private InstitutionsService institutionsService;

    @DynamicPropertySource
    static void registerOpenApiProperties(DynamicPropertyRegistry registry) {
        registry.add("springdoc.api-docs.enabled", () -> true);
        registry.add("springdoc.api-docs.path", () -> "/swagger-ui/v3/api-docs");
        registry.add("springdoc.swagger-ui.enabled", () -> true);
        registry.add("springdoc.api-docs.version", () -> "OPENAPI_3_0");
        registry.add("springdoc.writer-with-order-by-keys", () -> true);
        registry.add("brainid.swagger.title", () -> "BrainID");
        registry.add("brainid.swagger.description", () -> "BrainID identity and authorization API");
        registry.add("brainid.swagger.version",
                () -> System.getProperty("brainid.api-docs.version", "0.1.0-alpha.1"));
        registry.add("brainid.auth.jwt.secret", () -> "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");
        registry.add("brainid.auth.jwt.refresh.secret", () -> "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789");
        registry.add("brainid.crypto.reciprocal", () -> "api-docs-reciprocal-key");
    }

    @Test
    void generatesOpenApiFragment() throws Exception {
        String body = mockMvc.perform(get("/swagger-ui/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        JsonNode document = new ObjectMapper().readTree(body);
        assertThat(document.path("openapi").asText()).startsWith("3.0");
        assertThat(document.path("paths").size()).isPositive();

        writeFragment(body);
    }

    private void writeFragment(String body) throws IOException {
        Path output = Path.of(System.getProperty(OUTPUT_PROPERTY, "build/api-docs/mgpt.json"));
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output, body, StandardCharsets.UTF_8);
    }
}
