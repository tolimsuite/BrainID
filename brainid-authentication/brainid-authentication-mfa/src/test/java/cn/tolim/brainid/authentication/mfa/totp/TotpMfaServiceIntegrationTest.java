package cn.tolim.brainid.authentication.mfa.totp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.totp.TotpEnrollment;
import cn.tolim.brainid.authentication.mfa.MfaPostgresTestSupport;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredential;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialSummary;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialType;
import cn.tolim.brainid.authentication.mfa.credential.NewMfaCredential;
import cn.tolim.brainid.authentication.mfa.error.MfaErrorCodes;
import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnCredentialRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TotpMfaServiceIntegrationTest extends MfaPostgresTestSupport {

    private static final byte[] RFC_6238_SHA256_SEED =
            "12345678901234567890123456789012".getBytes(StandardCharsets.US_ASCII);
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final TotpSettings SETTINGS = new TotpSettings("BrainID", 1, 5);

    private TotpMfaService service;

    @BeforeEach
    void setUpService() {
        service = new TotpMfaService(mfaCredentials, crypto().totp(), CLOCK, SETTINGS);
    }

    @Test
    void verifiesTheRfc6238Sha256VectorThroughTheService() {
        long accountId = createAccount("alice");
        TotpEnrollment enrollment = seedCredential(accountId, "authenticator");
        TotpMfaService rfcService = new TotpMfaService(
                mfaCredentials, crypto().totp(), Clock.fixed(Instant.ofEpochSecond(59), ZoneOffset.UTC), SETTINGS);

        assertThat(crypto().totp().generate(enrollment.keyId(), Instant.ofEpochSecond(59)))
                .isEqualTo("119246");
        assertThat(rfcService.verify(accountId, "119246")).isTrue();
        assertThat(rfcService.verify(accountId, "119247")).isFalse();
    }

    @Test
    void acceptsCodesFromTheConfiguredWindowAndRejectsLaterOnes() {
        long accountId = createAccount("alice");
        TotpEnrollment enrollment = seedCredential(accountId, "authenticator");

        assertThat(service.verify(accountId, codeAt(enrollment, -30))).isTrue();
        assertThat(service.verify(accountId, codeAt(enrollment, 0))).isTrue();
        assertThat(service.verify(accountId, codeAt(enrollment, 30))).isTrue();
        assertThat(service.verify(accountId, codeAt(enrollment, 60))).isFalse();
        assertThat(service.verify(accountId, codeAt(enrollment, -60))).isFalse();
    }

    @Test
    void recordsTheSuccessfulUse() {
        long accountId = createAccount("alice");
        TotpEnrollment enrollment = seedCredential(accountId, "authenticator");

        assertThat(service.verify(accountId, codeAt(enrollment, 0))).isTrue();

        MfaCredential stored = onlyCredential(accountId);
        assertThat(stored.lastUsedAt()).isEqualTo(NOW);
        assertThat(stored.version()).isEqualTo(1);
    }

    @Test
    void rejectsBlankMalformedAndAbsentCodesWithoutThrowing() {
        long accountId = createAccount("alice");
        seedCredential(accountId, "authenticator");
        long withoutCredentials = createAccount("bob");

        assertThat(service.verify(accountId, null)).isFalse();
        assertThat(service.verify(accountId, "   ")).isFalse();
        assertThat(service.verify(accountId, "12345")).isFalse();
        assertThat(service.verify(accountId, "abcdef")).isFalse();
        assertThat(service.verify(withoutCredentials, "123456")).isFalse();
    }

    @Test
    void verifiesAgainstAnyEnabledCredentialOfTheAccount() {
        long accountId = createAccount("alice");
        seedCredential(accountId, "first");
        TotpEnrollment second = seedCredential(accountId, "second");

        assertThat(service.verify(accountId, codeAt(second, 0))).isTrue();
        assertThat(mfaCredentials.countEnabled(accountId, MfaCredentialType.TOTP)).isEqualTo(2);
    }

    @Test
    void enrollStoresOnlyTheManagedKeyAndReturnsAOneTimeView() {
        long accountId = createAccount("alice@example.com");

        TotpEnrollmentView view = service.enroll(accountId, "alice@example.com", " phone ");

        assertThat(view.name()).isEqualTo("phone");
        assertThat(view.secretBase32()).matches("[A-Z2-7]+");
        assertThat(view.algorithm()).isEqualTo("SHA256");
        assertThat(view.digits()).isEqualTo(6);
        assertThat(view.periodSeconds()).isEqualTo(30);
        assertThat(view.otpauthUri())
                .startsWith("otpauth://totp/BrainID:alice@example.com?secret=" + view.secretBase32())
                .contains("&issuer=BrainID&algorithm=SHA256&digits=6&period=30");
        assertThat(view.toString()).doesNotContain(view.secretBase32(), view.otpauthUri());

        MfaCredential stored = onlyCredential(accountId);
        assertThat(stored.secretKeyId()).startsWith("totp-");
        assertThat(stored.credentialId()).isNull();
        assertThat(stored.webauthn()).isNull();
        assertThat(storedCredentialTexts()).noneMatch(text -> text.contains(view.secretBase32()));
        assertThat(service.verify(accountId, crypto().totp().generate(stored.secretKeyId(), NOW))).isTrue();
    }

    @Test
    void enrollRejectsDuplicateNamesIgnoringCase() {
        long accountId = createAccount("alice");
        service.enroll(accountId, "alice", "Phone");

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> service.enroll(accountId, "alice", " phone "))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CREDENTIAL_NAME_TAKEN));
        assertThat(countCredentialRows()).isEqualTo(1);
    }

    @Test
    void enrollEnforcesTheConfiguredLimitButDisabledCredentialsFreeASlot() {
        long accountId = createAccount("alice");
        TotpMfaService limited = new TotpMfaService(
                mfaCredentials, crypto().totp(), CLOCK, new TotpSettings("BrainID", 1, 2));
        limited.enroll(accountId, "alice", "first");
        limited.enroll(accountId, "alice", "second");

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> limited.enroll(accountId, "alice", "third"))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_ENROLLMENT_LIMIT_REACHED));

        limited.disable(accountId, onlyEnabledCredential(accountId, "first").id());
        assertThat(limited.enroll(accountId, "alice", "third").name()).isEqualTo("third");
    }

    @Test
    void disableMarksTheCredentialAndDestroysTheManagedKey() {
        long accountId = createAccount("alice");
        TotpEnrollmentView view = service.enroll(accountId, "alice", "phone");
        MfaCredential credential = onlyCredential(accountId);
        assertThat(credential.disabled()).isFalse();
        String code = crypto().totp().generate(credential.secretKeyId(), NOW);

        service.disable(accountId, view.credentialId());

        MfaCredential disabled = onlyCredential(accountId);
        assertThat(disabled.disabled()).isTrue();
        assertThat(disabled.secretKeyId()).isEqualTo(credential.secretKeyId());
        assertThatExceptionOfType(RuntimeException.class)
                .isThrownBy(() -> crypto().totp().generate(credential.secretKeyId(), NOW));
        assertThat(service.verify(accountId, code)).isFalse();
    }

    @Test
    void disableRejectsUnknownOrForeignCredentials() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        long credentialId = service.enroll(alice, "alice", "phone").credentialId();

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.disable(alice, credentialId + 1))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CREDENTIAL_NOT_FOUND));
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.disable(bob, credentialId));
        assertThat(onlyCredential(alice).disabled()).isFalse();
    }

    @Test
    void disableRejectsCredentialsOfOtherFactors() {
        long accountId = createAccount("alice");
        MfaCredential webauthn = mfaCredentials.create(new NewMfaCredential(
                accountId,
                MfaCredentialType.WEBAUTHN,
                "passkey",
                null,
                "Y3JlZGVudGlhbA",
                new WebAuthnCredentialRecord("YXR0ZXN0YXRpb24", "Y2xpZW50", List.of("internal"), true, false, false),
                0));

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.disable(accountId, webauthn.id()))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CREDENTIAL_FACTOR_MISMATCH));
        assertThat(mfaCredentials.findById(accountId, webauthn.id())).get()
                .satisfies(stored -> assertThat(stored.disabled()).isFalse());
    }

    @Test
    void listReturnsSafeMetadataOnly() {
        long accountId = createAccount("alice");
        service.enroll(accountId, "alice", "phone");
        mfaCredentials.create(new NewMfaCredential(
                accountId,
                MfaCredentialType.WEBAUTHN,
                "passkey",
                null,
                "Y3JlZGVudGlhbA",
                new WebAuthnCredentialRecord("YXR0ZXN0YXRpb24", "Y2xpZW50", List.of("internal"), true, false, false),
                0));

        List<MfaCredentialSummary> summaries = service.list(accountId);

        assertThat(summaries).hasSize(1);
        assertThat(summaries.getFirst().type()).isEqualTo(MfaCredentialType.TOTP);
        assertThat(summaries.getFirst().name()).isEqualTo("phone");
        assertThat(summaries.getFirst().disabled()).isFalse();
        assertThat(summaries.getFirst().toString()).doesNotContain("totp-");
    }

    @Test
    void enrollRejectsUnknownAccounts() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.enroll(999_999L, "ghost", "phone"))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_ACCOUNT_NOT_FOUND));
        assertThat(countCredentialRows()).isZero();
    }

    @Test
    void rejectsInvalidNamesAndAccountIdentifiers() {
        long accountId = createAccount("alice");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.enroll(0, "alice", "phone"))
                .withMessage("accountId must be positive but was 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.enroll(accountId, " ", "phone"))
                .withMessage("accountName must not be blank");
        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.enroll(accountId, "alice", " "))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CREDENTIAL_NAME_INVALID));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.verify(0, "123456"))
                .withMessage("accountId must be positive but was 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.list(-1))
                .withMessage("accountId must be positive but was -1");
    }

    private TotpEnrollment seedCredential(long accountId, String name) {
        TotpEnrollment enrollment = crypto().totp().importSecret(RFC_6238_SHA256_SEED);
        mfaCredentials.create(new NewMfaCredential(
                accountId, MfaCredentialType.TOTP, name, enrollment.keyId(), null, null, 0));
        return enrollment;
    }

    private String codeAt(TotpEnrollment enrollment, long offsetSeconds) {
        return crypto().totp().generate(enrollment.keyId(), NOW.plus(Duration.ofSeconds(offsetSeconds)));
    }

    private MfaCredential onlyCredential(long accountId) {
        List<MfaCredential> credentials = mfaCredentials.findByAccountId(accountId);
        assertThat(credentials).hasSize(1);
        return credentials.getFirst();
    }

    private MfaCredential onlyEnabledCredential(long accountId, String name) {
        return mfaCredentials.findEnabled(accountId, MfaCredentialType.TOTP).stream()
                .filter(credential -> credential.name().equals(name))
                .findFirst()
                .orElseThrow();
    }
}