package cn.tolim.brainid.mgt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.identitysource.core.event.IdentitySourceEventListenerRunner;
import cn.tolim.brainid.mgt.initializer.DefaultAdministratorInitializer;
import cn.tolim.brainid.mgt.initializer.DefaultAppGroupInitializer;
import cn.tolim.brainid.mgt.initializer.EncryptSecretInitializer;
import cn.tolim.brainid.mgt.initializer.GeoIpProviderInitializer;
import cn.tolim.brainid.mgt.initializer.RootOrganizationInitializer;
import cn.tolim.brainid.support.configrefresh.ConfigRefreshListenerRunner;
import cn.tolim.brainid.synchronizer.configuration.IdentitySourceBeanRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Tag("api-docs")
@SpringBootTest(
    classes = MgtApplication.class,
    properties = "spring.rabbitmq.listener.simple.auto-startup=false")
@AutoConfigureMockMvc(addFilters = false)
@Import(ApiDocsGenerationTest.OfflineRepositoryConfiguration.class)
class ApiDocsGenerationTest {

  static final String OUTPUT_PROPERTY = "brainid.api-docs.output";

  @Autowired private MockMvc mockMvc;

  @MockitoBean private SpringLiquibase springLiquibase;

  @MockitoBean private ConfigRefreshListenerRunner configRefreshListenerRunner;

  @MockitoBean private IdentitySourceEventListenerRunner identitySourceEventListenerRunner;

  @MockitoBean private IdentitySourceBeanRegistry identitySourceBeanRegistry;

  @MockitoBean private DefaultAdministratorInitializer defaultAdministratorInitializer;

  @MockitoBean private DefaultAppGroupInitializer defaultAppGroupInitializer;

  @MockitoBean private EncryptSecretInitializer encryptSecretInitializer;

  @MockitoBean private GeoIpProviderInitializer geoIpProviderInitializer;

  @MockitoBean private RootOrganizationInitializer rootOrganizationInitializer;

  @TestConfiguration(proxyBeanMethods = false)
  static class OfflineRepositoryConfiguration {

    @Bean
    @Primary
    SettingRepository emptySettingRepository() {
      SettingRepository repository = Mockito.mock(SettingRepository.class);
      Mockito.when(repository.findByNameIn(Mockito.anyList())).thenReturn(List.of());
      return repository;
    }

    @Bean
    @Primary
    @SuppressWarnings("rawtypes")
    FindByIndexNameSessionRepository emptySessionRepository() {
      return Mockito.mock(FindByIndexNameSessionRepository.class);
    }
  }

  @DynamicPropertySource
  static void registerOpenApiProperties(DynamicPropertyRegistry registry) {
    registry.add("springdoc.api-docs.enabled", () -> true);
    registry.add("springdoc.api-docs.path", () -> "/v3/api-docs");
    registry.add("springdoc.swagger-ui.enabled", () -> false);
    registry.add("springdoc.api-docs.version", () -> "OPENAPI_3_0");
    registry.add("springdoc.writer-with-order-by-keys", () -> true);
    registry.add("spring.cache.type", () -> "none");
    registry.add("spring.session.data.redis.configure-action", () -> "none");
    registry.add("spring.session.data.redis.repository-type", () -> "default");
    registry.add("spring.datasource.url", () -> "jdbc:postgresql://127.0.0.1:5432/brainid");
    registry.add("spring.datasource.username", () -> "brainid");
    registry.add("spring.datasource.password", () -> "brainid");
    registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
    registry.add("spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access", () -> false);
    registry.add("brainid.auth.client-secret", () -> "test-secret");
    registry.add("brainid.server.auth-public-base-url", () -> "https://sso.example.com");
    registry.add("brainid.server.mgt-public-base-url", () -> "https://console.example.com");
  }

  @Test
  void generatesOpenApiFragment() throws Exception {
    String body =
        mockMvc
            .perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);

    JsonNode document = JsonMapper.builder().build().readTree(body);
    assertThat(document.path("openapi").asText()).startsWith("3.0");
    assertThat(document.path("paths").size()).isPositive();

    writeFragment(body);
  }

  private void writeFragment(String body) throws IOException {
    Path output = Path.of(System.getProperty(OUTPUT_PROPERTY, "build/api-docs/mgt.json"));
    Files.createDirectories(output.toAbsolutePath().getParent());
    Files.writeString(output, body, StandardCharsets.UTF_8);
  }
}
