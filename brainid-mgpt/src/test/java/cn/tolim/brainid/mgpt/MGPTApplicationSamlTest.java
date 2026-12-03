package cn.tolim.brainid.mgpt;

import cn.tolim.brainid.mgpt.application.SAML20DetailsController;
import cn.tolim.brainid.communal.authentication.social.service.SocialSignOnProviderService;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint.AuthorizationEndpoint;
import cn.tolim.brainid.communal.protocol.saml20.provider.SingleSignOnEndpoint;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.HealthContributor;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.registry.HealthContributorRegistry;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = MGPTApplication.class)
@ActiveProfiles({"test", "saml-test"})
class MGPTApplicationSamlTest {

    private static final String TEST_RECIPROCAL_KEY = UUID.randomUUID().toString();
    private static final String TEST_JWT_SECRET =
            UUID.randomUUID() + "-" + UUID.randomUUID() + "-" + UUID.randomUUID();
    private static final String TEST_JWT_REFRESH_SECRET =
            UUID.randomUUID() + "-" + UUID.randomUUID() + "-" + UUID.randomUUID();
    private static final String TEST_ALIAS = "test-idp";

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private KeyStoreLoader keyStoreLoader;

    @Autowired
    private HealthContributorRegistry healthContributorRegistry;

    @MockitoBean
    private SocialSignOnProviderService socialSignOnProviderService;

    @DynamicPropertySource
    static void registerSecrets(DynamicPropertyRegistry registry) {
        registry.add("brainid.crypto.reciprocal", () -> TEST_RECIPROCAL_KEY);
        registry.add("brainid.auth.jwt.secret", () -> TEST_JWT_SECRET);
        registry.add("brainid.auth.jwt.refresh.secret", () -> TEST_JWT_REFRESH_SECRET);
    }

    @Test
    void loadsTheRealKeyStoreForManagementDetailsWithoutRuntimeProtocolEndpoints() {
        assertThat(keyStoreLoader.isLoaded()).isTrue();
        assertThat(keyStoreLoader.getAlias()).isEqualTo(TEST_ALIAS);
        assertThat(keyStoreLoader.getKeystoreType()).isEqualTo("JKS");
        boolean containsAlias = keyStoreLoader.withKeyStore(
                store -> store.containsAlias(TEST_ALIAS));
        assertThat(containsAlias).isTrue();

        assertThat(applicationContext.getBean(SAML20DetailsController.class)).isNotNull();
        assertThat(applicationContext.getBeanNamesForType(SingleSignOnEndpoint.class)).isEmpty();
        assertThat(applicationContext.getBeanNamesForType(AuthorizationEndpoint.class)).isEmpty();

        HealthContributor contributor =
                healthContributorRegistry.getContributor("samlKeyStore");
        assertThat(contributor).isInstanceOf(HealthIndicator.class);
        assertThat(((HealthIndicator) contributor).health().getStatus().getCode())
                .isEqualTo("UP");
    }
}
