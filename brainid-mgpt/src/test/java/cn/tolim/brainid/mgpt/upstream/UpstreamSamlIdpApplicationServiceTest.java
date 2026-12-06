package cn.tolim.brainid.mgpt.upstream;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.cert.X509CertUtils;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreType;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreUtil;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.ClassPathResource;

import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UpstreamSamlIdpApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T00:00:00Z");
    private static final String PEM_CERTIFICATE = pemCertificate();

    private UpstreamSamlIdpRepository repository;
    private HistorySystemLogsService systemLogsService;
    private UpstreamSamlIdpApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        repository = mock(UpstreamSamlIdpRepository.class);
        systemLogsService = mock(HistorySystemLogsService.class);
        service = new UpstreamSamlIdpApplicationService(repository, systemLogsService,
                Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void createStoresATenantScopedIdentityProvider() {
        when(repository.findByEntityId("inst-1", "https://idp.example.test/metadata"))
                .thenReturn(null);
        when(repository.insert(any(UpstreamSamlIdp.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UpstreamViews.UpstreamSamlIdpView created = service.create(request(
                "https://idp.example.test/metadata", "https://idp.example.test/oauth",
                null, PEM_CERTIFICATE, 1, null), currentUser);

        ArgumentCaptor<UpstreamSamlIdp> stored = ArgumentCaptor.forClass(UpstreamSamlIdp.class);
        verify(repository).insert(stored.capture());
        assertThat(stored.getValue().instId()).isEqualTo("inst-1");
        assertThat(stored.getValue().name()).isEqualTo("Corporate IdP");
        assertThat(stored.getValue().entityId()).isEqualTo("https://idp.example.test/metadata");
        assertThat(stored.getValue().sloUrl()).isNull();
        assertThat(stored.getValue().jitEnabled()).isTrue();
        assertThat(stored.getValue().status()).isEqualTo(UpstreamSamlIdp.ENABLED);
        assertThat(stored.getValue().createdBy()).isEqualTo("admin-1");
        assertThat(stored.getValue().createdDate()).isEqualTo(NOW);
        assertThat(stored.getValue().attributeMapping().username()).isEqualTo("uid");
        assertThat(created.jitEnabled()).isEqualTo(1);
        verify(systemLogsService).insert(eq("upstream_saml_idp"),
                eq("SAML identity provider Corporate IdP"), eq("create"), eq("success"),
                eq(currentUser), any(UpstreamSamlIdp.class));
    }

    @Test
    void createRejectsAnEndpointUrlThatIsNotAbsoluteHttp() {
        assertThatThrownBy(() -> service.create(request(
                "https://idp.example.test/metadata", "idp.example.test/oauth", null,
                PEM_CERTIFICATE, 1, 1), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("UPSTREAM_SAML_URL_INVALID"));
        verifyNoInteractions(repository);
    }

    @Test
    void createRejectsASigningCertificateThatIsNotPem() {
        assertThatThrownBy(() -> service.create(request(
                "https://idp.example.test/metadata", "https://idp.example.test/oauth", null,
                "not-a-certificate", 1, 1), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("UPSTREAM_SAML_CERT_INVALID"));
        verifyNoInteractions(repository);
    }

    @Test
    void createRejectsADuplicateEntityId() {
        when(repository.findByEntityId("inst-1", "https://idp.example.test/metadata"))
                .thenReturn(idp("idp-1", "inst-1"));

        assertThatThrownBy(() -> service.create(request(
                "https://idp.example.test/metadata", "https://idp.example.test/oauth", null,
                PEM_CERTIFICATE, 1, 1), currentUser))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("UPSTREAM_SAML_ENTITY_ID_EXISTS"));
        verify(repository, never()).insert(any());
    }

    @Test
    void listPagesThroughTheCurrentTenant() {
        when(repository.count("inst-1")).thenReturn(1L);
        when(repository.page("inst-1", 0, 20)).thenReturn(List.of(idp("idp-1", "inst-1")));

        PageResult<UpstreamViews.UpstreamSamlIdpView> page = service.list(null, null, currentUser);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.records()).isEqualTo(1);
        assertThat(page.total()).isEqualTo(1);
        assertThat(page.rows()).extracting(UpstreamViews.UpstreamSamlIdpView::id)
                .containsExactly("idp-1");
    }

    @Test
    void updateKeepsTheCreationAuditFields() {
        UpstreamSamlIdp existing = new UpstreamSamlIdp("idp-1", "inst-1", "Old IdP",
                "https://idp.example.test/old", "https://idp.example.test/oauth", null,
                PEM_CERTIFICATE, "urn:oasis:names:tc:SAML:2.0:nameid-format:persistent",
                new SamlAttributeMapping("uid", null, null), false, 0, "creator",
                Instant.parse("2026-01-01T00:00:00Z"));
        when(repository.find("inst-1", "idp-1")).thenReturn(existing);
        when(repository.findByEntityId("inst-1", "https://idp.example.test/metadata"))
                .thenReturn(existing);
        when(repository.update(any(UpstreamSamlIdp.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UpstreamViews.UpstreamSamlIdpView updated = service.update("idp-1", request(
                "https://idp.example.test/metadata", "https://idp.example.test/oauth2",
                null, PEM_CERTIFICATE, 0, null), currentUser);

        ArgumentCaptor<UpstreamSamlIdp> stored = ArgumentCaptor.forClass(UpstreamSamlIdp.class);
        verify(repository).update(stored.capture());
        assertThat(stored.getValue().entityId()).isEqualTo("https://idp.example.test/metadata");
        assertThat(stored.getValue().jitEnabled()).isFalse();
        assertThat(stored.getValue().status()).isZero();
        assertThat(stored.getValue().createdBy()).isEqualTo("creator");
        assertThat(stored.getValue().createdDate())
                .isEqualTo(Instant.parse("2026-01-01T00:00:00Z"));
        assertThat(updated.status()).isZero();
    }

    @Test
    void deleteRejectsAnUnknownIdentityProvider() {
        when(repository.find("inst-1", "missing")).thenReturn(null);

        assertThatThrownBy(() -> service.delete("missing", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("UPSTREAM_SAML_IDP_NOT_FOUND"));
        verify(repository, never()).delete(anyString(), anyString());
        verifyNoInteractions(systemLogsService);
    }

    @Test
    void deleteScopesToTheCurrentTenant() {
        when(repository.find("inst-1", "idp-1")).thenReturn(idp("idp-1", "inst-1"));
        when(repository.delete("inst-1", "idp-1")).thenReturn(true);

        service.delete("idp-1", currentUser);

        verify(repository).delete("inst-1", "idp-1");
        verify(systemLogsService).insert(eq("upstream_saml_idp"),
                eq("SAML identity provider Corporate IdP"), eq("delete"), eq("success"),
                eq(currentUser), any(UpstreamSamlIdp.class));
    }

    private static UpstreamViews.UpstreamSamlIdpRequest request(String entityId, String oauthUrl,
                                                               String sloUrl, String signingCert,
                                                               int jitEnabled, Integer status) {
        return new UpstreamViews.UpstreamSamlIdpRequest(
                " Corporate IdP ",
                entityId,
                oauthUrl,
                sloUrl,
                signingCert,
                "urn:oasis:names:tc:SAML:2.0:nameid-format:persistent",
                new SamlAttributeMapping("uid", "mail", "displayName"),
                jitEnabled,
                status);
    }

    private static UpstreamSamlIdp idp(String id, String instId) {
        return new UpstreamSamlIdp(id, instId, "Corporate IdP",
                "https://idp.example.test/metadata", "https://idp.example.test/oauth", null,
                PEM_CERTIFICATE, "urn:oasis:names:tc:SAML:2.0:nameid-format:persistent",
                new SamlAttributeMapping("uid", "mail", "displayName"), true, 1, "admin-1",
                NOW);
    }

    private static String pemCertificate() {
        try {
            var store = KeyStoreUtil.loadKeyStore(new ClassPathResource("keystore/test-idp.jks"),
                    "test-keystore-password".toCharArray(), KeyStoreType.JKS);
            X509Certificate certificate = (X509Certificate)
                    KeyStoreUtil.getCertificate(store, "test-idp");
            return "-----BEGIN CERTIFICATE-----\n"
                    + Base64.getMimeEncoder(64, new byte[]{'\n'})
                    .encodeToString(X509CertUtils.getCertEncodedDer(certificate))
                    + "\n-----END CERTIFICATE-----";
        } catch (Exception exception) {
            throw new IllegalStateException("The test certificate could not be loaded", exception);
        }
    }
}