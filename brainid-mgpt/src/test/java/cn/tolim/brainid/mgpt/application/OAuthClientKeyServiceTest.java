package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.assertion.OAuthClientKey;
import cn.tolim.brainid.communal.protocol.oauth20.assertion.OAuthClientKeyRepository;
import cn.tolim.brainid.communal.protocol.oauth20.assertion.OAuthClientKeyStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OAuthClientKeyServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private static final String INST_ID = "inst-1";

    private static final String APP_ID = "app-1";

    private OAuthClientKeyRepository repository;

    private AppsService appsService;

    private OAuthClientKeyService service;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        repository = mock(OAuthClientKeyRepository.class);
        appsService = mock(AppsService.class);
        service = new OAuthClientKeyService(repository, appsService,
                Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId(INST_ID);
    }

    @Test
    void createRejectsAnApplicationFromAnotherTenant() {
        when(appsService.get(APP_ID)).thenReturn(application("inst-2"));

        assertThatThrownBy(() -> service.create(APP_ID,
                new OAuthClientKeyViews.Create("kid-1", "RS256", "not-a-key"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Application not found")
                .hasFieldOrPropertyWithValue("code", "APPLICATION_NOT_FOUND");
        verify(repository, never()).insert(any());
    }

    @Test
    void createRejectsAMissingApplication() {
        when(appsService.get(APP_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.create(APP_ID,
                new OAuthClientKeyViews.Create("kid-1", "RS256", "not-a-key"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "APPLICATION_NOT_FOUND");
    }

    @Test
    void createRejectsAnUnsupportedAlgorithm() {
        when(appsService.get(APP_ID)).thenReturn(application(INST_ID));

        assertThatThrownBy(() -> service.create(APP_ID,
                new OAuthClientKeyViews.Create("kid-1", "HS256", "not-a-key"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("algorithm is not supported")
                .hasFieldOrPropertyWithValue("code", "CLIENT_KEY_INVALID");
        verify(repository, never()).insert(any());
    }

    @Test
    void createRejectsAnUnusablePublicKey() {
        when(appsService.get(APP_ID)).thenReturn(application(INST_ID));

        assertThatThrownBy(() -> service.create(APP_ID,
                new OAuthClientKeyViews.Create("kid-1", "RS256", "not-a-key"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not a usable RSA public key")
                .hasFieldOrPropertyWithValue("code", "CLIENT_KEY_INVALID");
    }

    @Test
    void createStoresTheNormalizedPublicKey() {
        when(appsService.get(APP_ID)).thenReturn(application(INST_ID));

        OAuthClientKeyViews.Key created = service.create(APP_ID,
                new OAuthClientKeyViews.Create("kid-1", "RS256", certificate()), currentUser);

        ArgumentCaptor<OAuthClientKey> captured = ArgumentCaptor.forClass(OAuthClientKey.class);
        verify(repository).insert(captured.capture());
        OAuthClientKey stored = captured.getValue();
        assertThat(stored.id()).isEqualTo(created.id()).isNotBlank();
        assertThat(stored.instId()).isEqualTo(INST_ID);
        assertThat(stored.clientId()).isEqualTo(APP_ID);
        assertThat(stored.kid()).isEqualTo("kid-1");
        assertThat(stored.alg()).isEqualTo("RS256");
        assertThat(stored.publicKey()).startsWith("-----BEGIN PUBLIC KEY-----");
        assertThat(stored.status()).isEqualTo(OAuthClientKeyStatus.ACTIVE);
        assertThat(stored.createdDate()).isEqualTo(NOW);
        assertThat(stored.modifiedDate()).isNull();
        assertThat(created.alg()).isEqualTo("RS256");
        assertThat(created.status()).isEqualTo("ACTIVE");
        assertThat(created.createdDate()).isEqualTo(NOW.toString());
    }

    @Test
    void disableRejectsAnUnknownKey() {
        when(appsService.get(APP_ID)).thenReturn(application(INST_ID));
        when(repository.find(INST_ID, APP_ID, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.disable(APP_ID, "missing", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Client key was not found")
                .hasFieldOrPropertyWithValue("code", "CLIENT_KEY_NOT_FOUND");
        verify(repository, never()).updateStatus(anyString(), anyString(), anyString(), any(),
                any());
    }

    @Test
    void disableMarksAnExistingKeyAsDisabled() {
        OAuthClientKey key = key(OAuthClientKeyStatus.ACTIVE);
        when(appsService.get(APP_ID)).thenReturn(application(INST_ID));
        when(repository.find(INST_ID, APP_ID, key.id())).thenReturn(Optional.of(key));
        when(repository.updateStatus(INST_ID, APP_ID, key.id(), OAuthClientKeyStatus.DISABLED,
                NOW)).thenReturn(true);

        OAuthClientKeyViews.Key disabled = service.disable(APP_ID, key.id(), currentUser);

        assertThat(disabled.id()).isEqualTo(key.id());
        assertThat(disabled.status()).isEqualTo("DISABLED");
        assertThat(disabled.modifiedDate()).isEqualTo(NOW.toString());
        verify(repository).updateStatus(INST_ID, APP_ID, key.id(), OAuthClientKeyStatus.DISABLED,
                NOW);
    }

    @Test
    void deleteRejectsAnUnknownKey() {
        when(appsService.get(APP_ID)).thenReturn(application(INST_ID));
        when(repository.find(INST_ID, APP_ID, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(APP_ID, "missing", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "CLIENT_KEY_NOT_FOUND");
        verify(repository, never()).delete(anyString(), anyString(), anyString());
    }

    @Test
    void deleteRemovesAnExistingKey() {
        OAuthClientKey key = key(OAuthClientKeyStatus.ACTIVE);
        when(appsService.get(APP_ID)).thenReturn(application(INST_ID));
        when(repository.find(INST_ID, APP_ID, key.id())).thenReturn(Optional.of(key));
        when(repository.delete(INST_ID, APP_ID, key.id())).thenReturn(true);

        assertThatCode(() -> service.delete(APP_ID, key.id(), currentUser))
                .doesNotThrowAnyException();
        verify(repository).delete(INST_ID, APP_ID, key.id());
    }

    private static Apps application(String instId) {
        Apps application = new Apps();
        application.setId(APP_ID);
        application.setInstId(instId);
        return application;
    }

    private static OAuthClientKey key(OAuthClientKeyStatus status) {
        return new OAuthClientKey("key-1", INST_ID, APP_ID, "kid-1", "RS256", "pem", status, NOW,
                null);
    }

    private static String certificate() {
        try (InputStream input = OAuthClientKeyServiceTest.class.getClassLoader()
                .getResourceAsStream("cert/saml-trust-test.pem")) {
            if (input == null) {
                throw new IllegalStateException("Missing test resource: cert/saml-trust-test.pem");
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}