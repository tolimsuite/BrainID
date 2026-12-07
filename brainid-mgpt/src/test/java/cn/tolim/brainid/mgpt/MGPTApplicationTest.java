package cn.tolim.brainid.mgpt;

import cn.tolim.brainid.communal.authentication.social.service.SocialSignOnProviderService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.approval.endpoint.OAuth20AccessConfirmationEndpoint;
import cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint.AuthorizationEndpoint;
import cn.tolim.brainid.mgpt.login.LoginApplicationService;
import cn.tolim.brainid.mgpt.login.LoginViews;
import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = MGPTApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@EnabledIf("externalDatabaseConfigured")
@Tag("database")
class MGPTApplicationTest {

    private static final String TEST_RECIPROCAL_KEY = UUID.randomUUID().toString();
    private static final String TEST_JWT_SECRET =
            UUID.randomUUID() + "-" + UUID.randomUUID() + "-" + UUID.randomUUID();
    private static final String TEST_JWT_REFRESH_SECRET =
            UUID.randomUUID() + "-" + UUID.randomUUID() + "-" + UUID.randomUUID();

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
                    .withExposedPorts(6379);

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SocialSignOnProviderService socialSignOnProviderService;

    @MockitoBean
    private LoginApplicationService loginApplicationService;

    @DynamicPropertySource
    static void registerSecrets(DynamicPropertyRegistry registry) {
        registry.add("brainid.crypto.reciprocal", () -> TEST_RECIPROCAL_KEY);
        registry.add("brainid.auth.jwt.secret", () -> TEST_JWT_SECRET);
        registry.add("brainid.auth.jwt.refresh.secret", () -> TEST_JWT_REFRESH_SECRET);
        registry.add("spring.datasource.url",
                () -> requiredSetting("BRAINID_TEST_DATABASE_URL", "brainid.test.database.url"));
        registry.add("spring.datasource.username",
                () -> requiredSetting("BRAINID_TEST_DATABASE_USERNAME",
                        "brainid.test.database.username"));
        registry.add("spring.datasource.password",
                () -> requiredSetting("BRAINID_TEST_DATABASE_PASSWORD",
                        "brainid.test.database.password"));
        registry.add("brainid.server.persistence", () -> 2);
        registry.add("spring.redis.host", REDIS::getHost);
        registry.add("spring.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.redis.password", () -> "");
    }

    @Test
    void startsManagementApplicationWithoutProtocolRuntimeEndpoints() {
        assertThat(applicationContext.getBean(MGPTApplication.class)).isNotNull();
        assertThat(applicationContext.getBeanNamesForType(AuthorizationEndpoint.class)).isEmpty();
        assertThat(applicationContext.getBeanNamesForType(
                OAuth20AccessConfirmationEndpoint.class)).isEmpty();
    }

    @Test
    void exposesPublicLoginUnderTheManagementApiPrefix() throws Exception {
        when(loginApplicationService.options()).thenReturn(ApiEnvelope.success(
                new LoginViews.LoginOptions(null, "NONE", "state")));

        mockMvc.perform(get("/apis/brainid.tolim.cn/v1alpha1/login/get"))
                .andExpect(status().isOk());
    }

    @Test
    void exposesCaptchaUnderThePublicLoginPath() throws Exception {
        mockMvc.perform(get("/apis/brainid.tolim.cn/v1alpha1/login/captcha")
                        .param("captcha", "text"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.image").isNotEmpty());
    }

    @Test
    void rejectsAuthenticatedManagementPathsWithoutACredential() throws Exception {
        mockMvc.perform(post("/apis/brainid.tolim.cn/v1alpha1/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("/problems/access_denied"));
        mockMvc.perform(get("/apis/brainid.tolim.cn/v1alpha1/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("/problems/access_denied"));
    }

    @Test
    void exposesHealthWithoutAuthenticationButProtectsOtherActuatorEndpoints()
            throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void exposesRefreshEndpointWithoutAManagementBearer()
            throws Exception {
        String refreshPath = "/apis/brainid.tolim.cn/v1alpha1/auth/token/refresh";
        mockMvc.perform(post(refreshPath).param("refresh_token", "invalid"))
                .andExpect(status().isUnauthorized());
    }

    static boolean externalDatabaseConfigured() {
        return databaseSetting("BRAINID_TEST_DATABASE_URL", "brainid.test.database.url") != null;
    }

    private static String requiredSetting(String environmentName, String propertyName) {
        String value = databaseSetting(environmentName, propertyName);
        if (value == null) {
            throw new IllegalStateException(
                    environmentName + " must be configured for database tests");
        }
        return value;
    }

    private static String databaseSetting(String environmentName, String propertyName) {
        String value = System.getenv(environmentName);
        if (value == null || value.isBlank()) {
            value = System.getProperty(propertyName);
        }
        return value == null || value.isBlank() ? null : value;
    }
}
