package cn.tolim.brainid.authentication.mfa.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.authentication.mfa.MfaPostgresTestSupport;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredential;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialType;
import cn.tolim.brainid.authentication.mfa.credential.NewMfaCredential;
import cn.tolim.brainid.authentication.mfa.error.MfaErrorCodes;
import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnCredentialRecord;
import org.junit.jupiter.api.Test;

class MybatisMfaCredentialRepositoryIntegrationTest extends MfaPostgresTestSupport {

    private static final WebAuthnCredentialRecord STORED_RECORD = new WebAuthnCredentialRecord(
            "YXR0ZXN0YXRpb25PYmplY3Q", "Y2xpZW50RGF0YUpzb24", List.of("hybrid", "internal"), true, true, false);

    @Test
    void createsAndReadsBackATotpCredential() {
        long accountId = createAccount("alice");

        MfaCredential created = mfaCredentials.create(totp(accountId, "phone", "totp-key"));

        assertThat(created.id()).isPositive();
        assertThat(created.accountId()).isEqualTo(accountId);
        assertThat(created.type()).isEqualTo(MfaCredentialType.TOTP);
        assertThat(created.name()).isEqualTo("phone");
        assertThat(created.secretKeyId()).isEqualTo("totp-key");
        assertThat(created.credentialId()).isNull();
        assertThat(created.webauthn()).isNull();
        assertThat(created.signCount()).isZero();
        assertThat(created.disabled()).isFalse();
        assertThat(created.version()).isZero();
        assertThat(created.createdAt()).isNotNull();
        assertThat(created.updatedAt()).isNotNull();
        MfaCredential reloaded = mfaCredentials.findById(accountId, created.id()).orElseThrow();
        assertThat(reloaded.name()).isEqualTo("phone");
        assertThat(reloaded.secretKeyId()).isEqualTo("totp-key");
        assertThat(reloaded.createdAt()).isEqualTo(created.createdAt());
    }

    @Test
    void createsAndReadsBackAWebAuthnCredentialRecord() {
        long accountId = createAccount("alice");

        MfaCredential created = mfaCredentials.create(webauthn(accountId, "passkey", "credential-a", 7));

        MfaCredential stored = mfaCredentials.findById(accountId, created.id()).orElseThrow();
        assertThat(stored.type()).isEqualTo(MfaCredentialType.WEBAUTHN);
        assertThat(stored.credentialId()).isEqualTo("credential-a");
        assertThat(stored.secretKeyId()).isNull();
        assertThat(stored.signCount()).isEqualTo(7);
        assertThat(stored.webauthn()).isEqualTo(STORED_RECORD);
    }

    @Test
    void rejectsDuplicateCredentialIdsAcrossAccounts() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        mfaCredentials.create(webauthn(alice, "passkey", "credential-a", 0));

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> mfaCredentials.create(webauthn(bob, "passkey", "credential-a", 0)))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CREDENTIAL_ALREADY_REGISTERED));
    }

    @Test
    void rejectsCredentialsForUnknownAccounts() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> mfaCredentials.create(totp(999_999L, "phone", "totp-key")))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_ACCOUNT_NOT_FOUND));
        assertThat(countCredentialRows()).isZero();
    }

    @Test
    void findEnabledExcludesDisabledCredentials() {
        long accountId = createAccount("alice");
        MfaCredential first = mfaCredentials.create(totp(accountId, "first", "totp-key-a"));
        mfaCredentials.create(totp(accountId, "second", "totp-key-b"));
        mfaCredentials.disable(accountId, first.id(), NOW);

        assertThat(mfaCredentials.findEnabled(accountId, MfaCredentialType.TOTP))
                .extracting(MfaCredential::name)
                .containsExactly("second");
        assertThat(mfaCredentials.countEnabled(accountId, MfaCredentialType.TOTP)).isEqualTo(1);
        assertThat(mfaCredentials.findByAccountId(accountId)).hasSize(2);
    }

    @Test
    void existsEnabledByNameIgnoresCaseAndDisabledCredentials() {
        long accountId = createAccount("alice");
        MfaCredential credential = mfaCredentials.create(totp(accountId, "Phone", "totp-key"));

        assertThat(mfaCredentials.existsEnabledByName(accountId, MfaCredentialType.TOTP, "phone")).isTrue();
        assertThat(mfaCredentials.existsEnabledByName(accountId, MfaCredentialType.TOTP, "PHONE")).isTrue();
        assertThat(mfaCredentials.existsEnabledByName(accountId, MfaCredentialType.TOTP, "tablet")).isFalse();
        assertThat(mfaCredentials.existsEnabledByName(accountId, MfaCredentialType.WEBAUTHN, "phone")).isFalse();

        mfaCredentials.disable(accountId, credential.id(), NOW);

        assertThat(mfaCredentials.existsEnabledByName(accountId, MfaCredentialType.TOTP, "phone")).isFalse();
    }

    @Test
    void markUsedIsScopedToTheOwningEnabledCredential() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        MfaCredential credential = mfaCredentials.create(totp(alice, "phone", "totp-key"));

        assertThat(mfaCredentials.markUsed(bob, credential.id(), NOW)).isFalse();
        assertThat(mfaCredentials.markUsed(alice, credential.id(), NOW)).isTrue();
        assertThat(mfaCredentials.findById(alice, credential.id()).orElseThrow().lastUsedAt()).isEqualTo(NOW);

        mfaCredentials.disable(alice, credential.id(), NOW);

        assertThat(mfaCredentials.markUsed(alice, credential.id(), NOW.plusSeconds(30))).isFalse();
    }

    @Test
    void disableIsScopedAndIdempotent() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        MfaCredential credential = mfaCredentials.create(totp(alice, "phone", "totp-key"));

        assertThat(mfaCredentials.disable(bob, credential.id(), NOW)).isFalse();
        assertThat(mfaCredentials.disable(alice, credential.id(), NOW)).isTrue();
        assertThat(mfaCredentials.disable(alice, credential.id(), NOW)).isFalse();
        assertThat(mfaCredentials.findById(alice, credential.id()).orElseThrow().disabled()).isTrue();
    }

    @Test
    void advanceSignatureCounterRequiresTheExpectedCount() {
        long accountId = createAccount("alice");
        MfaCredential credential = mfaCredentials.create(webauthn(accountId, "passkey", "credential-a", 3));

        assertThat(mfaCredentials.advanceSignatureCounter(accountId, credential.id(), 3, 4, NOW)).isTrue();
        assertThat(mfaCredentials.advanceSignatureCounter(accountId, credential.id(), 4, 5, NOW)).isTrue();
        assertThat(mfaCredentials.advanceSignatureCounter(accountId, credential.id(), 3, 6, NOW)).isFalse();

        MfaCredential stored = mfaCredentials.findById(accountId, credential.id()).orElseThrow();
        assertThat(stored.signCount()).isEqualTo(5);
        assertThat(stored.lastUsedAt()).isEqualTo(NOW);
    }

    @Test
    void findsCredentialsByCredentialIdAcrossAccountsAndByIdWithinTheAccount() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        MfaCredential credential = mfaCredentials.create(webauthn(alice, "passkey", "credential-a", 0));

        assertThat(mfaCredentials.findByCredentialId("credential-a"))
                .hasValueSatisfying(found -> assertThat(found.id()).isEqualTo(credential.id()));
        assertThat(mfaCredentials.findByCredentialId("credential-b")).isEmpty();
        assertThat(mfaCredentials.findById(bob, credential.id())).isEmpty();
    }

    @Test
    void listsEveryCredentialInInsertionOrder() {
        long accountId = createAccount("alice");
        mfaCredentials.create(totp(accountId, "first", "totp-key-a"));
        mfaCredentials.create(webauthn(accountId, "second", "credential-a", 0));

        assertThat(mfaCredentials.findByAccountId(accountId))
                .extracting(MfaCredential::name)
                .containsExactly("first", "second");
    }

    private static NewMfaCredential totp(long accountId, String name, String keyId) {
        return new NewMfaCredential(accountId, MfaCredentialType.TOTP, name, keyId, null, null, 0);
    }

    private static NewMfaCredential webauthn(long accountId, String name, String credentialId, long signCount) {
        return new NewMfaCredential(
                accountId, MfaCredentialType.WEBAUTHN, name, null, credentialId, STORED_RECORD, signCount);
    }
}