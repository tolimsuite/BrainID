package cn.tolim.brainid.mgpt.identityprovider;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfig;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfigService;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfigStore;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderSecretCipher;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderType;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.invocation.InvocationOnMock;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IdentityProviderConfigApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-06-01T00:00:00Z");

    private IdentityProviderConfigStore store;
    private AuditEventPublisher publisher;
    private IdentityProviderConfigApplicationService service;
    private UserInfo currentUser;

    @BeforeAll
    static void configureReciprocalKey() {
        PasswordReciprocal.setReciprocalKey("0123456789abcdef0123456789abcdef");
    }

    @BeforeEach
    void setUp() {
        store = mock(IdentityProviderConfigStore.class);
        publisher = mock(AuditEventPublisher.class);
        service = new IdentityProviderConfigApplicationService(
                new IdentityProviderConfigService(store), publisher,
                Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void saveEncryptsANewApiKeyForTheCurrentInstitution() {
        when(store.find("inst-1", IdentityProviderType.FACE)).thenReturn(Optional.empty());
        when(store.upsert(any())).thenAnswer(IdentityProviderConfigApplicationServiceTest::stored);

        IdentityProviderViews.ConfigView view = service.save("face",
                new IdentityProviderViews.ConfigRequest("https://face.example.test/verify",
                        "provider-key", null, null), currentUser);

        ArgumentCaptor<IdentityProviderConfig> captured =
                ArgumentCaptor.forClass(IdentityProviderConfig.class);
        verify(store).upsert(captured.capture());
        IdentityProviderConfig persisted = captured.getValue();
        assertThat(persisted.instId()).isEqualTo("inst-1");
        assertThat(persisted.type()).isEqualTo(IdentityProviderType.FACE);
        assertThat(persisted.endpoint()).isEqualTo("https://face.example.test/verify");
        assertThat(persisted.apiKeyCiphertext()).isNotBlank().isNotEqualTo("provider-key");
        assertThat(IdentityProviderSecretCipher.decrypt(persisted.apiKeyCiphertext()))
                .isEqualTo("provider-key");
        assertThat(persisted.timeoutSeconds()).isEqualTo(5);
        assertThat(persisted.status()).isEqualTo(1);
        assertThat(persisted.createdBy()).isEqualTo("admin");
        assertThat(persisted.createdDate()).isEqualTo(NOW);
        assertThat(persisted.modifiedBy()).isEqualTo("admin");
        assertThat(persisted.modifiedDate()).isEqualTo(NOW);
        assertThat(view.id()).isEqualTo("config-1");
        assertThat(view.apiKeyConfigured()).isTrue();
        verify(publisher).publish(eq("inst-1"), isNull(), eq("admin-1"), eq("admin"),
                eq("IDENTITY_PROVIDER_CONFIG_CREATED"), eq("identity_provider_config"),
                eq("config-1"), any());
    }

    @Test
    void saveKeepsTheStoredApiKeyWhenTheRequestApiKeyIsBlank() {
        IdentityProviderConfig existing = existingConfig();
        when(store.find("inst-1", IdentityProviderType.IDV)).thenReturn(Optional.of(existing));
        when(store.upsert(any())).thenAnswer(IdentityProviderConfigApplicationServiceTest::stored);

        IdentityProviderViews.ConfigView view = service.save("idv",
                new IdentityProviderViews.ConfigRequest("https://idv.example.test/v2/", " ",
                        12, 2), currentUser);

        ArgumentCaptor<IdentityProviderConfig> captured =
                ArgumentCaptor.forClass(IdentityProviderConfig.class);
        verify(store).upsert(captured.capture());
        IdentityProviderConfig persisted = captured.getValue();
        assertThat(persisted.apiKeyCiphertext()).isEqualTo(existing.apiKeyCiphertext());
        assertThat(IdentityProviderSecretCipher.decrypt(persisted.apiKeyCiphertext()))
                .isEqualTo("old-key");
        assertThat(persisted.endpoint()).isEqualTo("https://idv.example.test/v2/");
        assertThat(persisted.timeoutSeconds()).isEqualTo(12);
        assertThat(persisted.status()).isEqualTo(2);
        assertThat(persisted.createdDate()).isEqualTo(existing.createdDate());
        assertThat(view.apiKeyConfigured()).isTrue();
        verify(publisher).publish(eq("inst-1"), isNull(), eq("admin-1"), eq("admin"),
                eq("IDENTITY_PROVIDER_CONFIG_UPDATED"), eq("identity_provider_config"),
                eq("config-1"), any());
    }

    @Test
    void saveRejectsAnUnknownProviderType() {
        assertThatThrownBy(() -> service.save("voice",
                new IdentityProviderViews.ConfigRequest("https://voice.example.test", null, 5, 1),
                currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("IDENTITY_PROVIDER_TYPE_INVALID"));
        verify(store, never()).upsert(any());
    }

    @Test
    void pageListsOnlyTheCurrentInstitution() {
        when(store.count("inst-1")).thenReturn(1L);
        when(store.list("inst-1", 20, 0)).thenReturn(List.of(existingConfig()));

        IdentityProviderViews.ConfigPage page = service.page(null, null, currentUser);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.total()).isEqualTo(1);
        assertThat(page.rows()).singleElement().satisfies(row -> {
            assertThat(row.type()).isEqualTo("idv");
            assertThat(row.apiKeyConfigured()).isTrue();
        });
        verify(store).count("inst-1");
        verify(store).list("inst-1", 20, 0);
    }

    private static IdentityProviderConfig existingConfig() {
        return new IdentityProviderConfig("config-1", "inst-1", IdentityProviderType.IDV,
                "https://idv.example.test/v1/",
                IdentityProviderSecretCipher.encrypt("old-key"), 7, 1, "admin",
                NOW.minusSeconds(60), "admin", NOW.minusSeconds(30));
    }

    private static IdentityProviderConfig stored(InvocationOnMock invocation) {
        IdentityProviderConfig config = invocation.getArgument(0);
        return new IdentityProviderConfig("config-1", config.instId(), config.type(),
                config.endpoint(), config.apiKeyCiphertext(), config.timeoutSeconds(),
                config.status(), config.createdBy(), config.createdDate(), config.modifiedBy(),
                config.modifiedDate());
    }
}