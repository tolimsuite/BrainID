package cn.tolim.brainid.mgpt.radius;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.radius.RadiusClient;
import cn.tolim.brainid.communal.data.radius.RadiusClientRepository;
import cn.tolim.brainid.communal.data.radius.RadiusSecretCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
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

class RadiusClientApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T00:00:00Z");
    private static final String KEY = "radius-client-secret-key-for-tests";

    private RadiusClientRepository repository;

    private AuditEventPublisher publisher;

    private RadiusClientApplicationService service;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        repository = mock(RadiusClientRepository.class);
        publisher = mock(AuditEventPublisher.class);
        service = new RadiusClientApplicationService(repository, publisher, KEY,
                Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void createStoresAnEncryptedSecretForTheCurrentInstitution() {
        when(repository.insert(any())).thenAnswer(invocation -> {
            RadiusClient stored = invocation.getArgument(0);
            return new RadiusClient("client-1", stored.instId(), stored.name(), stored.cidr(),
                    stored.secretCiphertext(), stored.status(), stored.createdDate());
        });

        RadiusClientViews.ClientView created =
                service.create(request("branch-vpn", "10.0.0.0/8", "shared-secret", null),
                        currentUser);

        ArgumentCaptor<RadiusClient> stored = ArgumentCaptor.forClass(RadiusClient.class);
        verify(repository).insert(stored.capture());
        RadiusClient client = stored.getValue();
        assertThat(client.instId()).isEqualTo("inst-1");
        assertThat(client.name()).isEqualTo("branch-vpn");
        assertThat(client.cidr()).isEqualTo("10.0.0.0/8");
        assertThat(client.status()).isEqualTo(1);
        assertThat(client.createdDate()).isEqualTo(NOW);
        assertThat(client.secretCiphertext())
                .isNotEqualTo("shared-secret".getBytes(StandardCharsets.UTF_8));
        assertThat(RadiusSecretCipher.decrypt(KEY.getBytes(StandardCharsets.UTF_8), "branch-vpn",
                client.secretCiphertext()))
                .containsExactly("shared-secret".getBytes(StandardCharsets.UTF_8));
        assertThat(created.id()).isEqualTo("client-1");
        verify(publisher).publish(eq("inst-1"), isNull(), eq("admin-1"), eq("admin"),
                eq("RADIUS_CLIENT_CREATED"), eq("radius_client"), eq("client-1"), any());
    }

    @Test
    void createRejectsAMissingSecret() {
        assertThatThrownBy(() -> service.create(request("branch-vpn", "10.0.0.0/8", null, null),
                currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("RADIUS_CLIENT_SECRET_REQUIRED"));
        verify(repository, never()).insert(any());
    }

    @Test
    void createRejectsAnInvalidCidr() {
        assertThatThrownBy(() -> service.create(request("branch-vpn", "not-a-cidr", "secret",
                null), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("RADIUS_CLIENT_CIDR_INVALID"));
        verify(repository, never()).insert(any());
    }

    @Test
    void createFailsWhenTheSecretKeyIsNotConfigured() {
        RadiusClientApplicationService unconfigured = new RadiusClientApplicationService(
                repository, publisher, "", Clock.fixed(NOW, ZoneOffset.UTC));

        assertThatThrownBy(() -> unconfigured.create(
                request("branch-vpn", "10.0.0.0/8", "shared-secret", null), currentUser))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("brainid.radius.client-secret-key");
        verify(repository, never()).insert(any());
    }

    @Test
    void updateKeepsTheStoredSecretWhenTheNameIsUnchanged() {
        RadiusClient existing = client("branch-vpn", "shared-secret");
        when(repository.find("inst-1", "client-1")).thenReturn(Optional.of(existing));
        when(repository.update(any())).thenReturn(true);

        service.update("client-1", request("branch-vpn", "10.0.0.0/8", null, 2), currentUser);

        ArgumentCaptor<RadiusClient> updated = ArgumentCaptor.forClass(RadiusClient.class);
        verify(repository).update(updated.capture());
        assertThat(updated.getValue().secretCiphertext())
                .containsExactly(existing.secretCiphertext());
        assertThat(updated.getValue().status()).isEqualTo(2);
        verify(publisher).publish(eq("inst-1"), isNull(), eq("admin-1"), eq("admin"),
                eq("RADIUS_CLIENT_UPDATED"), eq("radius_client"), eq("client-1"), any());
    }

    @Test
    void updateReEncryptsTheStoredSecretWhenTheNameChanges() {
        RadiusClient existing = client("branch-vpn", "shared-secret");
        when(repository.find("inst-1", "client-1")).thenReturn(Optional.of(existing));
        when(repository.update(any())).thenReturn(true);

        service.update("client-1", request("branch-vpn-renamed", "10.0.0.0/8", null, 1),
                currentUser);

        ArgumentCaptor<RadiusClient> updated = ArgumentCaptor.forClass(RadiusClient.class);
        verify(repository).update(updated.capture());
        assertThat(RadiusSecretCipher.decrypt(KEY.getBytes(StandardCharsets.UTF_8),
                "branch-vpn-renamed", updated.getValue().secretCiphertext()))
                .containsExactly("shared-secret".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void updateReplacesTheSecretWhenOneIsProvided() {
        RadiusClient existing = client("branch-vpn", "shared-secret");
        when(repository.find("inst-1", "client-1")).thenReturn(Optional.of(existing));
        when(repository.update(any())).thenReturn(true);

        service.update("client-1", request("branch-vpn", "10.0.0.0/8", "new-secret", 1),
                currentUser);

        ArgumentCaptor<RadiusClient> updated = ArgumentCaptor.forClass(RadiusClient.class);
        verify(repository).update(updated.capture());
        assertThat(RadiusSecretCipher.decrypt(KEY.getBytes(StandardCharsets.UTF_8), "branch-vpn",
                updated.getValue().secretCiphertext()))
                .containsExactly("new-secret".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void deleteRejectsAClientFromAnotherInstitution() {
        when(repository.find("inst-1", "client-2")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete("client-2", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("RADIUS_CLIENT_NOT_FOUND"));
        verify(repository, never()).delete(any(), any());
    }

    @Test
    void deleteRemovesTheClientAndPublishesAnAuditEvent() {
        RadiusClient existing = client("branch-vpn", "shared-secret");
        when(repository.find("inst-1", "client-1")).thenReturn(Optional.of(existing));
        when(repository.delete("inst-1", "client-1")).thenReturn(true);

        service.delete("client-1", currentUser);

        verify(repository).delete("inst-1", "client-1");
        verify(publisher).publish(eq("inst-1"), isNull(), eq("admin-1"), eq("admin"),
                eq("RADIUS_CLIENT_DELETED"), eq("radius_client"), eq("client-1"), any());
    }

    @Test
    void pageListsClientsOfTheCurrentInstitution() {
        when(repository.page("inst-1", 20, 0))
                .thenReturn(List.of(client("branch-vpn", "shared-secret")));
        when(repository.count("inst-1")).thenReturn(1L);

        RadiusClientViews.ClientPage page = service.page(null, null, currentUser);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.total()).isEqualTo(1);
        assertThat(page.rows()).singleElement()
                .satisfies(row -> assertThat(row.name()).isEqualTo("branch-vpn"));
    }

    private static RadiusClientViews.ClientRequest request(String name, String cidr,
                                                           String secret, Integer status) {
        return new RadiusClientViews.ClientRequest(name, cidr, secret, status);
    }

    private static RadiusClient client(String name, String secret) {
        byte[] ciphertext = RadiusSecretCipher.encrypt(KEY.getBytes(StandardCharsets.UTF_8),
                name, secret.getBytes(StandardCharsets.UTF_8));
        return new RadiusClient("client-1", "inst-1", name, "10.0.0.0/8", ciphertext, 1, NOW);
    }
}