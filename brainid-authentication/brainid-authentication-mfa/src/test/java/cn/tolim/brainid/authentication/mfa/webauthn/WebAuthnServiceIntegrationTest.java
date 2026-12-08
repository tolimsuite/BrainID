package cn.tolim.brainid.authentication.mfa.webauthn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.authentication.mfa.MfaPostgresTestSupport;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredential;
import cn.tolim.brainid.authentication.mfa.error.MfaErrorCodes;
import cn.tolim.brainid.authentication.mfa.error.MfaVerificationException;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import com.webauthn4j.WebAuthnAuthenticationManager;
import com.webauthn4j.WebAuthnRegistrationManager;
import com.webauthn4j.converter.util.ObjectConverter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WebAuthnServiceIntegrationTest extends MfaPostgresTestSupport {

    private static final String RP_ID = "id.example.com";
    private static final String RP_NAME = "BrainID Test";
    private static final String ORIGIN = "https://id.example.com";
    private static final Duration CHALLENGE_TTL = Duration.ofMinutes(5);
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private InMemoryCache cache;
    private WebAuthnSettings settings;
    private WebAuthnChallengeStore challenges;
    private WebAuthnService service;
    private WebAuthnTestAuthenticator authenticator;

    @BeforeEach
    void setUpService() {
        cache = new InMemoryCache();
        settings = new WebAuthnSettings(RP_ID, RP_NAME, ORIGIN, Duration.ofSeconds(60), true, CHALLENGE_TTL);
        challenges = new WebAuthnChallengeStore(cache, crypto().digests(), crypto().randomTokens(), settings);
        ObjectConverter objectConverter = new ObjectConverter();
        service = new WebAuthnService(
                mfaCredentials,
                challenges,
                new WebAuthnCredentialConverter(objectConverter),
                settings,
                WebAuthnRegistrationManager.createNonStrictWebAuthnRegistrationManager(objectConverter),
                new WebAuthnAuthenticationManager(List.of(), objectConverter),
                crypto().constantTime(),
                CLOCK);
        authenticator = new WebAuthnTestAuthenticator(crypto(), objectConverter, RP_ID, ORIGIN, true);
    }

    @Test
    void registrationOptionsCarryTheRelyingPartyUserAndAlgorithms() {
        long accountId = createAccount("alice");

        WebAuthnRegistrationOptions options = service.startRegistration(accountId, "alice", "Alice Doe");

        assertThat(options.rp().id()).isEqualTo(RP_ID);
        assertThat(options.rp().name()).isEqualTo(RP_NAME);
        assertThat(options.user().id()).isEqualTo(WebAuthnTestAuthenticator.base64Url(
                WebAuthnTestAuthenticator.accountHandle(accountId)));
        assertThat(options.user().name()).isEqualTo("alice");
        assertThat(options.user().displayName()).isEqualTo("Alice Doe");
        assertThat(Base64.getUrlDecoder().decode(options.challenge())).hasSize(32);
        assertThat(options.pubKeyCredParams())
                .extracting(WebAuthnRegistrationOptions.PublicKeyCredentialParameter::alg)
                .containsExactly(-7, -257);
        assertThat(options.pubKeyCredParams())
                .extracting(WebAuthnRegistrationOptions.PublicKeyCredentialParameter::type)
                .containsOnly("public-key");
        assertThat(options.timeout()).isEqualTo(60_000);
        assertThat(options.excludeCredentials()).isEmpty();
        assertThat(options.authenticatorSelection().residentKey()).isEqualTo("preferred");
        assertThat(options.authenticatorSelection().userVerification()).isEqualTo("required");
        assertThat(options.attestation()).isEqualTo("none");
        assertThat(cache.get(challenges.keyFor(accountId, WebAuthnCeremony.REGISTRATION), String.class))
                .contains(options.challenge());
        assertThat(cache.recordedTtl(challenges.keyFor(accountId, WebAuthnCeremony.REGISTRATION)))
                .contains(CHALLENGE_TTL);
    }

    @Test
    void registrationOptionsDefaultTheDisplayNameAndExcludeExistingCredentials() {
        long accountId = createAccount("alice");
        byte[] credentialId = credentialId();
        register(accountId, "macbook", credentialId);

        WebAuthnRegistrationOptions options = service.startRegistration(accountId, "alice", null);

        assertThat(options.user().displayName()).isEqualTo("alice");
        assertThat(options.excludeCredentials()).hasSize(1);
        assertThat(options.excludeCredentials().getFirst().id())
                .isEqualTo(WebAuthnTestAuthenticator.base64Url(credentialId));
        assertThat(options.excludeCredentials().getFirst().transports()).containsExactly("internal");
    }

    @Test
    void registersAndAuthenticatesAPasskeyEndToEnd() {
        long accountId = createAccount("alice");
        byte[] credentialId = credentialId();
        WebAuthnRegistrationOptions registrationOptions = service.startRegistration(accountId, "alice", "Alice");

        MfaCredential registered = service.finishRegistration(
                accountId,
                "macbook",
                authenticator.registration(registrationOptions.challenge(), credentialId, 0));

        assertThat(registered.type().name()).isEqualTo("WEBAUTHN");
        assertThat(registered.credentialId()).isEqualTo(WebAuthnTestAuthenticator.base64Url(credentialId));
        assertThat(registered.signCount()).isZero();
        assertThat(registered.disabled()).isFalse();
        assertThat(registered.webauthn().attestationObject()).isNotBlank();
        assertThat(registered.webauthn().clientDataJson()).isNotBlank();
        assertThat(registered.webauthn().transports()).containsExactly("internal");
        assertThat(registered.webauthn().userVerificationInitialized()).isTrue();

        WebAuthnAuthenticationOptions authenticationOptions = service.startAuthentication(accountId);
        assertThat(authenticationOptions.rpId()).isEqualTo(RP_ID);
        assertThat(authenticationOptions.userVerification()).isEqualTo("required");
        assertThat(authenticationOptions.allowCredentials()).hasSize(1);
        assertThat(authenticationOptions.allowCredentials().getFirst().id())
                .isEqualTo(WebAuthnTestAuthenticator.base64Url(credentialId));

        MfaCredential authenticated = service.finishAuthentication(
                accountId,
                authenticator.authentication(
                        authenticationOptions.challenge(), credentialId, 1, WebAuthnTestAuthenticator.accountHandle(accountId)));

        assertThat(authenticated.id()).isEqualTo(registered.id());
        assertThat(authenticated.signCount()).isEqualTo(1);
        assertThat(authenticated.lastUsedAt()).isEqualTo(NOW);
        assertThat(authenticated.version()).isEqualTo(1);
    }

    @Test
    void registrationChallengeIsSingleUse() {
        long accountId = createAccount("alice");
        byte[] credentialId = credentialId();
        WebAuthnRegistrationOptions options = service.startRegistration(accountId, "alice", "Alice");
        service.finishRegistration(accountId, "macbook", authenticator.registration(options.challenge(), credentialId, 0));

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.finishRegistration(
                        accountId, "second", authenticator.registration(options.challenge(), credentialId(), 0)))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CHALLENGE_INVALID));
        assertThat(countCredentialRows()).isEqualTo(1);
    }

    @Test
    void registrationChallengeExpiresWithTheConfiguredTtl() {
        long accountId = createAccount("alice");
        WebAuthnRegistrationOptions options = service.startRegistration(accountId, "alice", "Alice");
        assertThat(cache.delete(challenges.keyFor(accountId, WebAuthnCeremony.REGISTRATION))).isTrue();

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.finishRegistration(
                        accountId, "macbook", authenticator.registration(options.challenge(), credentialId(), 0)))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CHALLENGE_INVALID));
    }

    @Test
    void registrationChallengeIsBoundToTheAccountAndCeremony() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        WebAuthnRegistrationOptions options = service.startRegistration(alice, "alice", "Alice");
        byte[] credentialId = credentialId();

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.finishRegistration(
                        bob, "macbook", authenticator.registration(options.challenge(), credentialId, 0)))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CHALLENGE_INVALID));
        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.finishAuthentication(
                        alice, authenticator.authentication(options.challenge(), credentialId, 0, null)))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CHALLENGE_INVALID));
    }

    @Test
    void registrationRejectsUnknownAccounts() {
        WebAuthnRegistrationOptions options = service.startRegistration(999_999L, "ghost", "Ghost");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.finishRegistration(
                        999_999L, "macbook", authenticator.registration(options.challenge(), credentialId(), 0)))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_ACCOUNT_NOT_FOUND));
        assertThat(countCredentialRows()).isZero();
    }

    @Test
    void registrationRejectsDuplicateCredentialIds() {
        long accountId = createAccount("alice");
        byte[] credentialId = credentialId();
        register(accountId, "macbook", credentialId);
        WebAuthnRegistrationOptions options = service.startRegistration(accountId, "alice", "Alice");

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> service.finishRegistration(
                        accountId, "second", authenticator.registration(options.challenge(), credentialId, 0)))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CREDENTIAL_ALREADY_REGISTERED));
        assertThat(countCredentialRows()).isEqualTo(1);
    }

    @Test
    void registrationRejectsDuplicateNames() {
        long accountId = createAccount("alice");
        register(accountId, "macbook", credentialId());
        WebAuthnRegistrationOptions options = service.startRegistration(accountId, "alice", "Alice");

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> service.finishRegistration(
                        accountId, " MACBOOK ", authenticator.registration(options.challenge(), credentialId(), 0)))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CREDENTIAL_NAME_TAKEN));
    }

    @Test
    void registrationRejectsPresentedCredentialIdMismatchesAndWrongChallenges() {
        long accountId = createAccount("alice");
        WebAuthnRegistrationOptions options = service.startRegistration(accountId, "alice", "Alice");
        WebAuthnRegistrationResponse mismatched = authenticator.replacePresentedCredentialId(
                authenticator.registration(options.challenge(), credentialId(), 0), credentialId());

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.finishRegistration(accountId, "macbook", mismatched))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_WEBAUTHN_REGISTRATION_INVALID));

        WebAuthnRegistrationOptions retry = service.startRegistration(accountId, "alice", "Alice");
        WebAuthnRegistrationResponse wrongChallenge = authenticator.registration(
                retry.challenge(), "another-challenge", credentialId(), 0);
        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.finishRegistration(accountId, "macbook", wrongChallenge))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_WEBAUTHN_REGISTRATION_INVALID));
    }

    @Test
    void registrationRejectsMalformedPayloads() {
        long accountId = createAccount("alice");

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.finishRegistration(
                        accountId,
                        "macbook",
                        new WebAuthnRegistrationResponse("not base64url!", "Y2xpZW50", "YXR0ZXN0", List.of())))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_WEBAUTHN_REQUEST_INVALID));
        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.finishRegistration(
                        accountId,
                        " ",
                        new WebAuthnRegistrationResponse("Y3JlZA", "Y2xpZW50", "YXR0ZXN0", List.of())))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CREDENTIAL_NAME_INVALID));
    }

    @Test
    void authenticationRejectsUnknownDisabledAndForeignCredentials() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        byte[] credentialId = credentialId();
        MfaCredential registered = register(alice, "macbook", credentialId);
        WebAuthnAuthenticationOptions options = service.startAuthentication(alice);

        challenges.issue(bob, WebAuthnCeremony.AUTHENTICATION);
        assertThatExceptionOfType(MfaVerificationException.class)
                .isThrownBy(() -> service.finishAuthentication(
                        bob, authenticator.authentication(options.challenge(), credentialId, 1, null)))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(MfaErrorCodes.MFA_ASSERTION_INVALID));

        String unknownChallenge = challenges.issue(alice, WebAuthnCeremony.AUTHENTICATION);
        assertThatExceptionOfType(MfaVerificationException.class)
                .isThrownBy(() -> service.finishAuthentication(
                        alice, authenticator.authentication(unknownChallenge, credentialId(), 1, null)))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(MfaErrorCodes.MFA_ASSERTION_INVALID));

        mfaCredentials.disable(alice, registered.id(), NOW);
        String disabledChallenge = challenges.issue(alice, WebAuthnCeremony.AUTHENTICATION);
        assertThatExceptionOfType(MfaVerificationException.class)
                .isThrownBy(() -> service.finishAuthentication(
                        alice, authenticator.authentication(disabledChallenge, credentialId, 1, null)))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(MfaErrorCodes.MFA_ASSERTION_INVALID));
    }

    @Test
    void authenticationRejectsReplayedAndRegressedSignCounters() {
        long accountId = createAccount("alice");
        byte[] credentialId = credentialId();
        register(accountId, "macbook", credentialId);
        String firstChallenge = service.startAuthentication(accountId).challenge();
        assertThat(service.finishAuthentication(
                        accountId, authenticator.authentication(firstChallenge, credentialId, 5, null))
                .signCount())
                .isEqualTo(5);

        assertThatExceptionOfType(MfaVerificationException.class)
                .isThrownBy(() -> service.finishAuthentication(
                        accountId,
                        authenticator.authentication(service.startAuthentication(accountId).challenge(),
                                credentialId, 5, null)))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(MfaErrorCodes.MFA_ASSERTION_INVALID));
        assertThatExceptionOfType(MfaVerificationException.class)
                .isThrownBy(() -> service.finishAuthentication(
                        accountId,
                        authenticator.authentication(service.startAuthentication(accountId).challenge(),
                                credentialId, 4, null)))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(MfaErrorCodes.MFA_ASSERTION_INVALID));
        assertThat(mfaCredentials.findByCredentialId(WebAuthnTestAuthenticator.base64Url(credentialId))
                .orElseThrow()
                .signCount())
                .isEqualTo(5);
    }

    @Test
    void authenticationRejectsTamperedSignatures() {
        long accountId = createAccount("alice");
        byte[] credentialId = credentialId();
        register(accountId, "macbook", credentialId);
        String challenge = service.startAuthentication(accountId).challenge();
        WebAuthnAuthenticationResponse tampered = authenticator.corruptSignature(
                authenticator.authentication(challenge, credentialId, 1, null));

        assertThatExceptionOfType(MfaVerificationException.class)
                .isThrownBy(() -> service.finishAuthentication(accountId, tampered))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(MfaErrorCodes.MFA_ASSERTION_INVALID));
    }

    @Test
    void authenticationRejectsMismatchedUserHandlesAndAcceptsTheMatchingOne() {
        long accountId = createAccount("alice");
        byte[] credentialId = credentialId();
        register(accountId, "macbook", credentialId);

        String wrongHandleChallenge = service.startAuthentication(accountId).challenge();
        assertThatExceptionOfType(MfaVerificationException.class)
                .isThrownBy(() -> service.finishAuthentication(
                        accountId,
                        authenticator.authentication(
                                wrongHandleChallenge,
                                credentialId,
                                1,
                                WebAuthnTestAuthenticator.accountHandle(accountId + 1))))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(MfaErrorCodes.MFA_ASSERTION_INVALID));

        String matchingHandleChallenge = service.startAuthentication(accountId).challenge();
        assertThat(service.finishAuthentication(
                        accountId,
                        authenticator.authentication(
                                matchingHandleChallenge,
                                credentialId,
                                2,
                                WebAuthnTestAuthenticator.accountHandle(accountId)))
                .signCount())
                .isEqualTo(2);
    }

    @Test
    void startAuthenticationRequiresARegisteredCredential() {
        long accountId = createAccount("alice");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.startAuthentication(accountId))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(MfaErrorCodes.MFA_CREDENTIAL_NOT_FOUND));
    }

    private MfaCredential register(long accountId, String name, byte[] credentialId) {
        WebAuthnRegistrationOptions options = service.startRegistration(accountId, "alice", "Alice");
        return service.finishRegistration(
                accountId, name, authenticator.registration(options.challenge(), credentialId, 0));
    }

    private static byte[] credentialId() {
        return crypto().randomTokens().bytes(32);
    }
}