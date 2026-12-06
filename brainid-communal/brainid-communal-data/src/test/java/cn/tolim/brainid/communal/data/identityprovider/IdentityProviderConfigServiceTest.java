package cn.tolim.brainid.communal.data.identityprovider;

import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IdentityProviderConfigServiceTest {

    private static final Instant NOW = Instant.parse("2026-05-01T00:00:00Z");

    private final IdentityProviderConfigStore store = mock(IdentityProviderConfigStore.class);
    private final IdentityProviderConfigService service =
            new IdentityProviderConfigService(store);

    @BeforeAll
    static void configureReciprocalKey() {
        PasswordReciprocal.setReciprocalKey("0123456789abcdef0123456789abcdef");
    }

    @AfterEach
    void clearRequestAttributes() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void runtimeConfigReturnsTheActiveRowWithADecryptedApiKey() {
        when(store.find("inst-1", IdentityProviderType.FACE))
                .thenReturn(Optional.of(config(IdentityProviderType.FACE, 1, "db-key")));

        IdentityProviderRuntimeConfig runtime = service
                .runtimeConfig("inst-1", IdentityProviderType.FACE)
                .orElseThrow();

        assertThat(runtime.endpoint()).isEqualTo("https://face.example.test/verify");
        assertThat(runtime.apiKey()).isEqualTo("db-key");
        assertThat(runtime.timeoutSeconds()).isEqualTo(9);
    }

    @Test
    void runtimeConfigIgnoresAnInactiveRow() {
        when(store.find("inst-1", IdentityProviderType.IDV))
                .thenReturn(Optional.of(config(IdentityProviderType.IDV, 2, "db-key")));

        assertThat(service.runtimeConfig("inst-1", IdentityProviderType.IDV)).isEmpty();
    }

    @Test
    void currentRuntimeConfigResolvesTheInstitutionFromTheSession() {
        bindCurrentInst("inst-1");
        when(store.find("inst-1", IdentityProviderType.FACE))
                .thenReturn(Optional.of(config(IdentityProviderType.FACE, 1, "db-key")));

        IdentityProviderRuntimeConfig runtime = service
                .currentRuntimeConfig(IdentityProviderType.FACE)
                .orElseThrow();

        assertThat(runtime.apiKey()).isEqualTo("db-key");
    }

    @Test
    void currentRuntimeConfigWithoutARequestIsEmpty() {
        assertThat(service.currentRuntimeConfig(IdentityProviderType.FACE)).isEmpty();
    }

    private static void bindCurrentInst(String instId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        Institutions institutions = new Institutions();
        institutions.setId(instId);
        request.getSession().setAttribute(WebConstants.CURRENT_INST, institutions);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private static IdentityProviderConfig config(IdentityProviderType type, int status,
                                                 String apiKey) {
        return new IdentityProviderConfig("config-1", "inst-1", type,
                "https://" + type.code() + ".example.test/verify",
                IdentityProviderSecretCipher.encrypt(apiKey), 9, status, "admin", NOW, "admin",
                NOW);
    }
}