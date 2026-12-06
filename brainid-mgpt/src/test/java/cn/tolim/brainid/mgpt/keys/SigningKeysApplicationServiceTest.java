package cn.tolim.brainid.mgpt.keys;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.keys.SigningKey;
import cn.tolim.brainid.communal.data.keys.SigningKeyAlgorithm;
import cn.tolim.brainid.communal.data.keys.SigningKeyPurpose;
import cn.tolim.brainid.communal.data.keys.SigningKeyStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SigningKeysApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-06-01T00:00:00Z");
    private static final String RECIPROCAL_KEY = "signing-key-test-reciprocal-key-0123456789";

    private InMemorySigningKeyRepository repository;

    private HistorySystemLogsService systemLogsService;

    private SigningKeysApplicationService service;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        PasswordReciprocal.setReciprocalKey(RECIPROCAL_KEY);
        repository = new InMemorySigningKeyRepository();
        systemLogsService = mock(HistorySystemLogsService.class);
        service = new SigningKeysApplicationService(repository, PasswordReciprocal.getInstance(),
                systemLogsService, Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = user("admin", "inst-1");
    }

    @Test
    void generatesAnActiveKeyWithEncryptedPrivateMaterial() {
        SigningKeyViews.SigningKeyView created = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);

        assertThat(created.status()).isEqualTo("active");
        assertThat(created.algorithm()).isEqualTo("RS256");
        assertThat(created.publicKey()).startsWith("-----BEGIN PUBLIC KEY-----");
        assertThat(created.fingerprint()).isNotBlank();
        assertThat(created.activatedDate()).isEqualTo(NOW);
        assertThat(created.retiredDate()).isNull();

        SigningKey stored = repository.find("inst-1", created.id());
        assertThat(stored.privateKeyCiphertext()).doesNotContain("PRIVATE KEY");
        assertThat(PasswordReciprocal.getInstance().decoder(stored.privateKeyCiphertext()))
                .startsWith("-----BEGIN PRIVATE KEY-----");
        verify(systemLogsService).insert(eq("signing_key"), contains("oauth-primary"),
                eq("create"), eq("success"), eq(currentUser), any());
    }

    @Test
    void stagesAGeneratedKeyWhenAnotherKeyIsAlreadyActive() {
        SigningKeyViews.SigningKeyView first = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);

        SigningKeyViews.SigningKeyView second = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-next", "oauth", "RS256"), currentUser);

        assertThat(second.status()).isEqualTo("retired");
        assertThat(second.activatedDate()).isNull();
        assertThat(repository.findActive("inst-1", SigningKeyPurpose.OAUTH).id())
                .isEqualTo(first.id());
    }

    @Test
    void rejectsADuplicateKeyNameForTheSamePurpose() {
        service.generate(new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);

        assertThatThrownBy(() -> service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "ES256"),
                currentUser))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("SIGNING_KEY_NAME_EXISTS"));
    }

    @Test
    void allowsTheSameKeyNameForAnotherPurpose() {
        service.generate(new SigningKeyViews.GenerateRequest("primary", "oauth", "RS256"),
                currentUser);

        SigningKeyViews.SigningKeyView saml = service.generate(
                new SigningKeyViews.GenerateRequest("primary", "saml", "RS256"), currentUser);

        assertThat(saml.status()).isEqualTo("active");
    }

    @Test
    void activatesAStagedKeyAndRetiresThePreviousActiveKey() {
        service.generate(new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);
        SigningKeyViews.SigningKeyView staged = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-next", "oauth", "RS256"), currentUser);

        SigningKeyViews.SigningKeyView activated = service.activate(staged.id(), currentUser);

        assertThat(activated.status()).isEqualTo("active");
        assertThat(activated.activatedDate()).isEqualTo(NOW);
        assertThat(repository.findAll().stream()
                .filter(key -> key.status() == SigningKeyStatus.ACTIVE)
                .count()).isEqualTo(1);
        SigningKey previous = repository.findByName("inst-1", SigningKeyPurpose.OAUTH,
                "oauth-primary");
        assertThat(previous.status()).isEqualTo(SigningKeyStatus.RETIRED);
        assertThat(previous.retiredDate()).isEqualTo(NOW);
    }

    @Test
    void rejectsActivatingAnAlreadyActiveKey() {
        SigningKeyViews.SigningKeyView created = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);

        assertThatThrownBy(() -> service.activate(created.id(), currentUser))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("SIGNING_KEY_ALREADY_ACTIVE"));
    }

    @Test
    void rejectsActivatingARevokedKey() {
        repository.seed(new SigningKey("revoked-1", "inst-1", "oauth-revoked",
                SigningKeyPurpose.OAUTH, SigningKeyAlgorithm.RS256, "pem",
                "ciphertext", SigningKeyStatus.REVOKED, "admin", NOW, NOW, NOW));

        assertThatThrownBy(() -> service.activate("revoked-1", currentUser))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("SIGNING_KEY_REVOKED"));
    }

    @Test
    void retiresAnActiveKeyAndKeepsItInHistory() {
        SigningKeyViews.SigningKeyView created = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);

        SigningKeyViews.SigningKeyView retired = service.retire(created.id(), currentUser);

        assertThat(retired.status()).isEqualTo("retired");
        assertThat(retired.retiredDate()).isEqualTo(NOW);
        assertThat(repository.find("inst-1", created.id())).isNotNull();
        assertThat(repository.findActive("inst-1", SigningKeyPurpose.OAUTH)).isNull();
    }

    @Test
    void rejectsRetiringAKeyThatIsNotActive() {
        SigningKeyViews.SigningKeyView created = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);
        service.retire(created.id(), currentUser);

        assertThatThrownBy(() -> service.retire(created.id(), currentUser))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("SIGNING_KEY_NOT_ACTIVE"));
    }

    @Test
    void rotateReplacesTheActiveKeyAndKeepsTheUniqueActiveInvariant() {
        SigningKeyViews.SigningKeyView original = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);

        SigningKeyViews.SigningKeyView rotated = service.rotate(
                new SigningKeyViews.RotateRequest("oauth", "ES256", null), currentUser);

        assertThat(rotated.status()).isEqualTo("active");
        assertThat(rotated.algorithm()).isEqualTo("ES256");
        assertThat(rotated.name()).startsWith("oauth-");
        assertThat(rotated.publicKey()).startsWith("-----BEGIN PUBLIC KEY-----");
        SigningKey previous = repository.find("inst-1", original.id());
        assertThat(previous.status()).isEqualTo(SigningKeyStatus.RETIRED);
        assertThat(previous.retiredDate()).isEqualTo(NOW);
        assertThat(repository.findActive("inst-1", SigningKeyPurpose.OAUTH).id())
                .isEqualTo(rotated.id());
        assertThat(repository.findAll().stream()
                .filter(key -> key.status() == SigningKeyStatus.ACTIVE)
                .count()).isEqualTo(1);
    }

    @Test
    void rotateBootstrapsTheFirstKeyForThePurpose() {
        SigningKeyViews.SigningKeyView rotated = service.rotate(
                new SigningKeyViews.RotateRequest("saml", null, "saml-bootstrap"), currentUser);

        assertThat(rotated.status()).isEqualTo("active");
        assertThat(rotated.algorithm()).isEqualTo("RS256");
        assertThat(rotated.name()).isEqualTo("saml-bootstrap");
    }

    @Test
    void rejectsDeletingAnActiveKey() {
        SigningKeyViews.SigningKeyView created = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);

        assertThatThrownBy(() -> service.delete(created.id(), currentUser))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("SIGNING_KEY_DELETE_CONFLICT"));
        assertThat(repository.find("inst-1", created.id())).isNotNull();
    }

    @Test
    void deletesRetiredKeys() {
        SigningKeyViews.SigningKeyView created = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);
        service.retire(created.id(), currentUser);

        service.delete(created.id(), currentUser);

        assertThat(repository.find("inst-1", created.id())).isNull();
        verify(systemLogsService).insert(eq("signing_key"), contains("deleted"),
                eq("delete"), eq("success"), eq(currentUser), any());
    }

    @Test
    void rejectsKeysOfAnotherInstitutionAsNotFound() {
        SigningKeyViews.SigningKeyView created = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);

        UserInfo otherTenant = user("other-admin", "inst-2");

        assertThatThrownBy(() -> service.activate(created.id(), otherTenant))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("SIGNING_KEY_NOT_FOUND"));
        assertThatThrownBy(() -> service.delete(created.id(), otherTenant))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("SIGNING_KEY_NOT_FOUND"));
    }

    @Test
    void jwksPublishesActiveAndRetiredKeysWithoutPrivateMaterial() throws Exception {
        SigningKeyViews.SigningKeyView original = service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);
        SigningKeyViews.SigningKeyView rotated = service.rotate(
                new SigningKeyViews.RotateRequest("oauth", "RS256", null), currentUser);
        repository.seed(new SigningKey("revoked-1", "inst-1", "oauth-revoked",
                SigningKeyPurpose.OAUTH, SigningKeyAlgorithm.RS256, "pem",
                "ciphertext", SigningKeyStatus.REVOKED, "admin", NOW, NOW, NOW));

        SigningKeyViews.Jwks jwks = service.jwks("oauth", currentUser);

        assertThat(jwks.keys()).hasSize(2);
        assertThat(jwks.keys()).extracting(SigningKeyViews.Jwk::kid)
                .containsExactlyInAnyOrder(original.id(), rotated.id());
        assertThat(jwks.keys()).allSatisfy(key -> {
            assertThat(key.kty()).isEqualTo("RSA");
            assertThat(key.n()).isNotBlank();
            assertThat(key.fingerprint()).isNotBlank();
            assertThat(key.use()).isEqualTo("sig");
        });
        String json = new ObjectMapper().writeValueAsString(jwks);
        assertThat(json)
                .doesNotContain("privatekey")
                .doesNotContain("PRIVATE KEY")
                .doesNotContain("\"d\":")
                .doesNotContain("\"p\":");
    }

    @Test
    void jwksIsIsolatedToTheCurrentInstitution() {
        service.generate(new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);

        SigningKeyViews.Jwks otherTenantJwks = service.jwks("oauth", user("admin", "inst-2"));

        assertThat(otherTenantJwks.keys()).isEmpty();
    }

    @Test
    void rejectsAnUnknownJwksPurpose() {
        assertThatThrownBy(() -> service.jwks("oidc", currentUser))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("SIGNING_KEY_PURPOSE_INVALID"));
    }

    @Test
    void rejectsAnUnsupportedAlgorithm() {
        assertThatThrownBy(() -> service.generate(
                new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "HS256"),
                currentUser))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode())
                                .isEqualTo("SIGNING_KEY_ALGORITHM_INVALID"));
    }

    @Test
    void pagesOnlyTheCurrentInstitution() {
        service.generate(new SigningKeyViews.GenerateRequest("oauth-primary", "oauth", "RS256"),
                currentUser);
        repository.seed(new SigningKey("other-1", "inst-2", "oauth-primary",
                SigningKeyPurpose.OAUTH, SigningKeyAlgorithm.RS256, "pem", "ciphertext",
                SigningKeyStatus.ACTIVE, "admin", NOW, NOW, null));

        var page = service.page(null, null, currentUser);

        assertThat(page.records()).isEqualTo(1);
        assertThat(page.rows()).hasSize(1);
        assertThat(page.rows().getFirst().name()).isEqualTo("oauth-primary");
    }

    private static UserInfo user(String username, String instId) {
        UserInfo user = new UserInfo();
        user.setId(username + "-id");
        user.setUsername(username);
        user.setInstId(instId);
        return user;
    }
}