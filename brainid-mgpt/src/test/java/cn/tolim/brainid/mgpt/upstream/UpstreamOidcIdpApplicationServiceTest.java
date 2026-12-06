package cn.tolim.brainid.mgpt.upstream;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UpstreamOidcIdpApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-06-01T00:00:00Z");

    private UpstreamOidcIdpRepository repository;

    private OidcDiscoveryClient discoveryClient;

    private PasswordReciprocal secretCipher;

    private UpstreamOidcIdpApplicationService service;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        repository = mock(UpstreamOidcIdpRepository.class);
        discoveryClient = mock(OidcDiscoveryClient.class);
        secretCipher = mock(PasswordReciprocal.class);
        service = new UpstreamOidcIdpApplicationService(repository, discoveryClient,
                secretCipher, Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void createsAnEncryptedProviderForTheCurrentInstitution() {
        when(secretCipher.encode("client-secret")).thenReturn("$cipher$");
        when(repository.insert(any(UpstreamOidcIdp.class)))
                .thenAnswer(invocation -> stored(invocation.getArgument(0)));

        UpstreamOidcViews.IdpView created = service.create(
                request("https://idp.example.test", "client-secret"), currentUser);

        ArgumentCaptor<UpstreamOidcIdp> inserted = ArgumentCaptor.forClass(UpstreamOidcIdp.class);
        verify(repository).insert(inserted.capture());
        assertThat(inserted.getValue().instId()).isEqualTo("inst-1");
        assertThat(inserted.getValue().clientSecretCiphertext()).isEqualTo("$cipher$");
        assertThat(inserted.getValue().scopes()).isEqualTo("openid profile email");
        assertThat(inserted.getValue().status()).isEqualTo(ConstsStatus.ACTIVE);
        assertThat(inserted.getValue().createdBy()).isEqualTo("admin");
        assertThat(inserted.getValue().createdDate()).isEqualTo(NOW);
        assertThat(created.id()).isEqualTo("idp-1");
    }

    @Test
    void discoversEndpointsWhenTheRequestOmitsThem() {
        when(secretCipher.encode("client-secret")).thenReturn("$cipher$");
        when(discoveryClient.discover("https://idp.example.test"))
                .thenReturn(new OidcDiscoveryClient.OidcDiscoveryDocument(
                        "https://idp.example.test/authorize",
                        "https://idp.example.test/token",
                        "https://idp.example.test/userinfo",
                        "https://idp.example.test/jwks"));
        when(repository.insert(any(UpstreamOidcIdp.class)))
                .thenAnswer(invocation -> stored(invocation.getArgument(0)));

        service.create(new UpstreamOidcViews.IdpRequest("Corporate", "https://idp.example.test",
                "client-1", "client-secret", null, null, null, null, null, null, true, null),
                currentUser);

        ArgumentCaptor<UpstreamOidcIdp> inserted = ArgumentCaptor.forClass(UpstreamOidcIdp.class);
        verify(repository).insert(inserted.capture());
        assertThat(inserted.getValue().authorizationEndpoint())
                .isEqualTo("https://idp.example.test/authorize");
        assertThat(inserted.getValue().tokenEndpoint())
                .isEqualTo("https://idp.example.test/token");
        assertThat(inserted.getValue().userinfoEndpoint())
                .isEqualTo("https://idp.example.test/userinfo");
        assertThat(inserted.getValue().jwksUri()).isEqualTo("https://idp.example.test/jwks");
        assertThat(inserted.getValue().jitEnabled()).isTrue();
    }

    @Test
    void rejectsCreationWhenDiscoveryFails() {
        when(discoveryClient.discover("https://idp.example.test"))
                .thenThrow(new ValidationException("OIDC_DISCOVERY_FAILED",
                        "OpenID discovery failed for issuer https://idp.example.test"));

        assertThatThrownBy(() -> service.create(new UpstreamOidcViews.IdpRequest("Corporate",
                "https://idp.example.test", "client-1", "client-secret",
                null, null, null, null, null, null, false, null), currentUser))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_DISCOVERY_FAILED"));
        verify(repository, never()).insert(any());
    }

    @Test
    void requiresAClientSecretOnCreation() {
        assertThatThrownBy(() -> service.create(request("https://idp.example.test", null),
                currentUser))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_CLIENT_SECRET_REQUIRED"));
        verify(discoveryClient, never()).discover(any());
    }

    @Test
    void keepsTheStoredSecretWhenTheUpdateLeavesItBlank() {
        UpstreamOidcIdp existing = existing("$cipher$");
        when(repository.find("inst-1", "idp-1")).thenReturn(existing);
        when(repository.update(any(UpstreamOidcIdp.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.update("idp-1", request("https://idp.example.test", null), currentUser);

        ArgumentCaptor<UpstreamOidcIdp> updated = ArgumentCaptor.forClass(UpstreamOidcIdp.class);
        verify(repository).update(updated.capture());
        assertThat(updated.getValue().clientSecretCiphertext()).isEqualTo("$cipher$");
        verify(secretCipher, never()).encode(any());
    }

    @Test
    void encryptsANewSecretWhenTheUpdateProvidesOne() {
        when(repository.find("inst-1", "idp-1")).thenReturn(existing("$cipher$"));
        when(secretCipher.encode("rotated-secret")).thenReturn("$rotated$");
        when(repository.update(any(UpstreamOidcIdp.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.update("idp-1", request("https://idp.example.test", "rotated-secret"),
                currentUser);

        ArgumentCaptor<UpstreamOidcIdp> updated = ArgumentCaptor.forClass(UpstreamOidcIdp.class);
        verify(repository).update(updated.capture());
        assertThat(updated.getValue().clientSecretCiphertext()).isEqualTo("$rotated$");
    }

    @Test
    void rejectsAnAttributeMappingWithUnknownFields() {
        assertThatThrownBy(() -> service.create(new UpstreamOidcViews.IdpRequest("Corporate",
                "https://idp.example.test", "client-1", "client-secret", null,
                "https://idp.example.test/authorize", "https://idp.example.test/token",
                null, "https://idp.example.test/jwks", "{\"nickname\":\"nickname\"}",
                false, null), currentUser))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode())
                                .isEqualTo("OIDC_ATTRIBUTE_MAPPING_INVALID"));
        verify(repository, never()).insert(any());
    }

    @Test
    void pagesOnlyTheCurrentInstitution() {
        when(repository.count("inst-1")).thenReturn(1L);
        when(repository.page("inst-1", 0, 20)).thenReturn(List.of(existing("$cipher$")));

        UpstreamOidcViews.IdpPage page = service.page(null, null, currentUser);

        assertThat(page.total()).isEqualTo(1);
        assertThat(page.rows()).hasSize(1);
        assertThat(page.rows().getFirst().id()).isEqualTo("idp-1");
        verify(repository).count("inst-1");
        verify(repository).page("inst-1", 0, 20);
    }

    @Test
    void rejectsAnotherTenantsProviderAsNotFound() {
        when(repository.find("inst-1", "idp-2")).thenReturn(null);

        assertThatThrownBy(() -> service.get("idp-2", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_IDP_NOT_FOUND"));
    }

    @Test
    void deletesOnlyWithinTheCurrentInstitution() {
        when(repository.delete("inst-1", "idp-1")).thenReturn(true);

        service.delete("idp-1", currentUser);

        verify(repository).delete("inst-1", "idp-1");
    }

    @Test
    void reportsDiscoveryFailuresFromTheDiscoveryPreview() {
        when(discoveryClient.discover("https://idp.example.test"))
                .thenThrow(new ValidationException("OIDC_DISCOVERY_FAILED",
                        "OpenID discovery failed for issuer https://idp.example.test"));

        assertThatThrownBy(() -> service.discover(
                new UpstreamOidcViews.DiscoveryRequest("https://idp.example.test")))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_DISCOVERY_FAILED"));
    }

    private static UpstreamOidcViews.IdpRequest request(String issuer, String secret) {
        return new UpstreamOidcViews.IdpRequest("Corporate", issuer, "client-1", secret,
                null, "https://idp.example.test/authorize", "https://idp.example.test/token",
                null, "https://idp.example.test/jwks", null, false, null);
    }

    private static UpstreamOidcIdp existing(String secretCiphertext) {
        return new UpstreamOidcIdp("idp-1", "inst-1", "Corporate", "https://idp.example.test",
                "client-1", secretCiphertext, "openid profile email",
                "https://idp.example.test/authorize", "https://idp.example.test/token",
                null, "https://idp.example.test/jwks", null, false, ConstsStatus.ACTIVE,
                "admin", NOW);
    }

    private static UpstreamOidcIdp stored(UpstreamOidcIdp idp) {
        return new UpstreamOidcIdp("idp-1", idp.instId(), idp.name(), idp.issuer(),
                idp.clientId(), idp.clientSecretCiphertext(), idp.scopes(),
                idp.authorizationEndpoint(), idp.tokenEndpoint(), idp.userinfoEndpoint(),
                idp.jwksUri(), idp.attributeMapping(), idp.jitEnabled(), idp.status(),
                idp.createdBy(), idp.createdDate());
    }
}