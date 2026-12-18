package cn.tolim.brainid.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.support.configrefresh.ConfigRefreshListenerRunner;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(
    classes = AuthApplication.class,
    properties = "spring.rabbitmq.listener.simple.auto-startup=false")
@AutoConfigureMockMvc
@Import(LoginContinueFlowTest.OfflineRepositoryConfiguration.class)
class LoginContinueFlowTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private SpringLiquibase springLiquibase;

  @MockitoBean private ConfigRefreshListenerRunner configRefreshListenerRunner;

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
  static void registerProperties(DynamicPropertyRegistry registry) {
    registry.add("springdoc.api-docs.enabled", () -> false);
    registry.add("spring.cache.type", () -> "none");
    registry.add("spring.session.data.redis.configure-action", () -> "none");
    registry.add("spring.session.data.redis.repository-type", () -> "default");
    registry.add("spring.datasource.url", () -> "jdbc:postgresql://127.0.0.1:5432/brainid");
    registry.add("spring.datasource.username", () -> "brainid");
    registry.add("spring.datasource.password", () -> "brainid");
    registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
    registry.add("spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access", () -> false);
    registry.add("brainid.auth.clients.portal-secret", () -> "test-portal-secret");
    registry.add("brainid.auth.clients.mgt-secret", () -> "test-mgt-secret");
    registry.add("brainid.server.auth-public-base-url", () -> "https://sso.example.com");
    registry.add("brainid.server.portal-public-base-url", () -> "https://id.example.com");
    registry.add("brainid.server.mgt-public-base-url", () -> "https://console.example.com");
  }

  @Test
  void savesTheAuthorizeRequestAndContinuesToItAfterLogin() throws Exception {
    String codeChallenge =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                MessageDigest.getInstance("SHA-256")
                    .digest("test-verifier-0123456789".getBytes(StandardCharsets.US_ASCII)));
    MvcResult authorize =
        mockMvc
            .perform(
                get("/oauth2/authorize")
                    .queryParam("response_type", "code")
                    .queryParam("client_id", "portal")
                    .queryParam(
                        "redirect_uri", "https://id.example.com/login/oauth2/code/portal")
                    .queryParam("scope", "openid")
                    .queryParam("state", "state-1")
                    .queryParam("code_challenge", codeChallenge)
                    .queryParam("code_challenge_method", "S256")
                    .accept(MediaType.TEXT_HTML))
            .andExpect(status().is3xxRedirection())
            .andReturn();

    MockHttpSession session = (MockHttpSession) authorize.getRequest().getSession(false);
    assertThat(session).isNotNull();

    MvcResult continued =
        mockMvc
            .perform(
                get(BrainIdConstants.API_PATH + "/login/continue")
                    .session(session)
                    .accept(MediaType.TEXT_HTML))
            .andExpect(status().is3xxRedirection())
            .andReturn();

    String redirectedUrl =
        new String(
            continued.getResponse().getRedirectedUrl().getBytes(StandardCharsets.UTF_8),
            StandardCharsets.UTF_8);
    assertThat(redirectedUrl).contains("/oauth2/authorize").contains("state=state-1");
  }
}
