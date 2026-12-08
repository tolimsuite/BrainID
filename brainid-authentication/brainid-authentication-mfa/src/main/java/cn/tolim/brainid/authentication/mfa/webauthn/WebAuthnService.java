package cn.tolim.brainid.authentication.mfa.webauthn;

import java.nio.ByteBuffer;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.comparison.ConstantTime;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredential;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialRepository;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialType;
import cn.tolim.brainid.authentication.mfa.credential.NewMfaCredential;
import cn.tolim.brainid.authentication.mfa.domain.MfaFactor;
import cn.tolim.brainid.authentication.mfa.error.MfaErrorCodes;
import cn.tolim.brainid.authentication.mfa.error.MfaVerificationException;
import com.webauthn4j.WebAuthnAuthenticationManager;
import com.webauthn4j.WebAuthnRegistrationManager;
import com.webauthn4j.credential.CredentialRecord;
import com.webauthn4j.data.AuthenticationData;
import com.webauthn4j.data.AuthenticationParameters;
import com.webauthn4j.data.AuthenticationRequest;
import com.webauthn4j.data.PublicKeyCredentialParameters;
import com.webauthn4j.data.PublicKeyCredentialType;
import com.webauthn4j.data.RegistrationData;
import com.webauthn4j.data.RegistrationParameters;
import com.webauthn4j.data.RegistrationRequest;
import com.webauthn4j.data.attestation.AttestationObject;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.data.client.challenge.DefaultChallenge;
import com.webauthn4j.server.ServerProperty;

public final class WebAuthnService {

    private static final String PUBLIC_KEY = PublicKeyCredentialType.PUBLIC_KEY.getValue();
    private static final String ATTESTATION_NONE = "none";
    private static final String RESIDENT_KEY_PREFERRED = "preferred";
    private static final String USER_VERIFICATION_REQUIRED = "required";
    private static final String USER_VERIFICATION_PREFERRED = "preferred";

    private static final List<PublicKeyCredentialParameters> ALGORITHMS = List.of(
            new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.ES256),
            new PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.RS256));

    private final MfaCredentialRepository credentials;
    private final WebAuthnChallengeStore challenges;
    private final WebAuthnCredentialConverter converter;
    private final WebAuthnSettings settings;
    private final WebAuthnRegistrationManager registrationManager;
    private final WebAuthnAuthenticationManager authenticationManager;
    private final ConstantTime constantTime;
    private final Clock clock;

    public WebAuthnService(
            MfaCredentialRepository credentials,
            WebAuthnChallengeStore challenges,
            WebAuthnCredentialConverter converter,
            WebAuthnSettings settings,
            WebAuthnRegistrationManager registrationManager,
            WebAuthnAuthenticationManager authenticationManager,
            ConstantTime constantTime,
            Clock clock) {
        this.credentials = credentials;
        this.challenges = challenges;
        this.converter = converter;
        this.settings = settings;
        this.registrationManager = registrationManager;
        this.authenticationManager = authenticationManager;
        this.constantTime = constantTime;
        this.clock = clock;
    }

    public WebAuthnRegistrationOptions startRegistration(long accountId, String accountName, String displayName) {
        requireAccountId(accountId);
        String userName = requireAccountName(accountName);
        String userDisplayName = displayName == null || displayName.isBlank() ? userName : displayName.strip();
        String challenge = challenges.issue(accountId, WebAuthnCeremony.REGISTRATION);
        List<WebAuthnCredentialDescriptor> excludeCredentials =
                credentials.findEnabled(accountId, MfaCredentialType.WEBAUTHN).stream()
                        .map(WebAuthnService::descriptor)
                        .toList();
        return new WebAuthnRegistrationOptions(
                new WebAuthnRegistrationOptions.RelyingParty(settings.rpId(), settings.rpName()),
                new WebAuthnRegistrationOptions.User(
                        Base64Url.encode(accountHandle(accountId)), userName, userDisplayName),
                challenge,
                parameters(),
                settings.timeoutMillis(),
                excludeCredentials,
                new WebAuthnRegistrationOptions.AuthenticatorSelection(
                        RESIDENT_KEY_PREFERRED, userVerification()),
                ATTESTATION_NONE);
    }

    public MfaCredential finishRegistration(
            long accountId, String credentialName, WebAuthnRegistrationResponse response) {
        requireAccountId(accountId);
        Objects.requireNonNull(response, "response must not be null");
        String name = requireCredentialName(credentialName);
        if (credentials.existsEnabledByName(accountId, MfaCredentialType.WEBAUTHN, name)) {
            throw new ConflictException(
                    MfaErrorCodes.MFA_CREDENTIAL_NAME_TAKEN, "mfa credential name is already taken");
        }
        byte[] attestationObjectBytes = decode(response.attestationObject(), "attestationObject");
        byte[] clientDataJsonBytes = decode(response.clientDataJson(), "clientDataJson");
        byte[] presentedCredentialId = decode(response.credentialId(), "credentialId");
        byte[] challenge = consumeChallenge(accountId, WebAuthnCeremony.REGISTRATION);
        RegistrationData registrationData;
        try {
            registrationData = registrationManager.verify(
                    new RegistrationRequest(
                            attestationObjectBytes, clientDataJsonBytes, Set.copyOf(response.transports())),
                    registrationParameters(challenge));
        } catch (RuntimeException e) {
            throw new ValidationException(
                    MfaErrorCodes.MFA_WEBAUTHN_REGISTRATION_INVALID,
                    "webauthn registration could not be verified",
                    e);
        }
        AttestationObject attestationObject = registrationData.getAttestationObject();
        AttestedCredentialData attestedCredentialData =
                attestationObject.getAuthenticatorData().getAttestedCredentialData();
        if (attestedCredentialData == null) {
            throw new IllegalStateException("verified webauthn registration carries no attested credential data");
        }
        byte[] attestedCredentialId = attestedCredentialData.getCredentialId();
        if (!Arrays.equals(presentedCredentialId, attestedCredentialId)) {
            throw new ValidationException(
                    MfaErrorCodes.MFA_WEBAUTHN_REGISTRATION_INVALID,
                    "webauthn registration credential id does not match the attested credential");
        }
        String credentialId = Base64Url.encode(attestedCredentialId);
        if (credentials.findByCredentialId(credentialId).isPresent()) {
            throw new ConflictException(
                    MfaErrorCodes.MFA_CREDENTIAL_ALREADY_REGISTERED, "webauthn credential is already registered");
        }
        WebAuthnCredentialRecord stored = converter.toStoredRecord(
                attestationObject, registrationData.getCollectedClientData(), registrationData.getTransports());
        return credentials.create(new NewMfaCredential(
                accountId,
                MfaCredentialType.WEBAUTHN,
                name,
                null,
                credentialId,
                stored,
                attestationObject.getAuthenticatorData().getSignCount()));
    }

    public WebAuthnAuthenticationOptions startAuthentication(long accountId) {
        requireAccountId(accountId);
        List<WebAuthnCredentialDescriptor> allowCredentials =
                credentials.findEnabled(accountId, MfaCredentialType.WEBAUTHN).stream()
                        .map(WebAuthnService::descriptor)
                        .toList();
        if (allowCredentials.isEmpty()) {
            throw new NotFoundException(
                    MfaErrorCodes.MFA_CREDENTIAL_NOT_FOUND, "no webauthn credential is registered for account " + accountId);
        }
        String challenge = challenges.issue(accountId, WebAuthnCeremony.AUTHENTICATION);
        return new WebAuthnAuthenticationOptions(
                challenge, settings.timeoutMillis(), settings.rpId(), allowCredentials, userVerification());
    }

    public MfaCredential finishAuthentication(long accountId, WebAuthnAuthenticationResponse response) {
        requireAccountId(accountId);
        Objects.requireNonNull(response, "response must not be null");
        byte[] credentialId = decode(response.credentialId(), "credentialId");
        byte[] clientDataJson = decode(response.clientDataJson(), "clientDataJson");
        byte[] authenticatorData = decode(response.authenticatorData(), "authenticatorData");
        byte[] signature = decode(response.signature(), "signature");
        byte[] userHandle = response.userHandle() == null || response.userHandle().isBlank()
                ? null
                : decode(response.userHandle(), "userHandle");
        byte[] challenge = consumeChallenge(accountId, WebAuthnCeremony.AUTHENTICATION);
        MfaCredential credential = credentials.findByCredentialId(Base64Url.encode(credentialId))
                .filter(found -> found.accountId() == accountId
                        && found.type() == MfaCredentialType.WEBAUTHN
                        && !found.disabled())
                .orElseThrow(WebAuthnService::assertionInvalid);
        if (userHandle != null && !constantTime.matches(userHandle, accountHandle(accountId))) {
            throw assertionInvalid();
        }
        CredentialRecord credentialRecord = converter.toCredentialRecord(credential.webauthn(), credential.signCount());
        AuthenticationData authenticationData;
        try {
            authenticationData = authenticationManager.verify(
                    new AuthenticationRequest(
                            credentialId, userHandle, authenticatorData, clientDataJson, signature),
                    new AuthenticationParameters(
                            serverProperty(challenge),
                            credentialRecord,
                            List.of(credentialId),
                            settings.userVerificationRequired(),
                            true));
        } catch (RuntimeException e) {
            throw assertionInvalid();
        }
        long presentedSignCount = authenticationData.getAuthenticatorData().getSignCount();
        if (credential.signCount() > 0 && presentedSignCount <= credential.signCount()) {
            throw assertionInvalid();
        }
        Instant now = clock.instant();
        boolean advanced = credentials.advanceSignatureCounter(
                accountId, credential.id(), credential.signCount(), presentedSignCount, now);
        if (!advanced) {
            throw assertionInvalid();
        }
        return credentials.findById(accountId, credential.id())
                .orElseThrow(() -> new IllegalStateException(
                        "mfa credential disappeared after a verified assertion: " + credential.id()));
    }

    private RegistrationParameters registrationParameters(byte[] challenge) {
        return new RegistrationParameters(
                serverProperty(challenge), ALGORITHMS, settings.userVerificationRequired(), true);
    }

    private ServerProperty serverProperty(byte[] challenge) {
        return ServerProperty.builder()
                .origin(new Origin(settings.origin()))
                .rpId(settings.rpId())
                .challenge(new DefaultChallenge(challenge))
                .build();
    }

    private byte[] consumeChallenge(long accountId, WebAuthnCeremony ceremony) {
        String stored = challenges.consume(accountId, ceremony)
                .orElseThrow(() -> new ValidationException(
                        MfaErrorCodes.MFA_CHALLENGE_INVALID, "webauthn challenge is missing or expired"));
        try {
            return Base64Url.decode(stored);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("stored webauthn challenge is not base64url", e);
        }
    }

    private String userVerification() {
        return settings.userVerificationRequired() ? USER_VERIFICATION_REQUIRED : USER_VERIFICATION_PREFERRED;
    }

    private List<WebAuthnRegistrationOptions.PublicKeyCredentialParameter> parameters() {
        return ALGORITHMS.stream()
                .map(algorithm -> new WebAuthnRegistrationOptions.PublicKeyCredentialParameter(
                        PUBLIC_KEY, (int) algorithm.getAlg().getValue()))
                .toList();
    }

    private static WebAuthnCredentialDescriptor descriptor(MfaCredential credential) {
        return new WebAuthnCredentialDescriptor(
                PUBLIC_KEY, credential.credentialId(), credential.webauthn().transports());
    }

    private static byte[] accountHandle(long accountId) {
        return ByteBuffer.allocate(Long.BYTES).putLong(accountId).array();
    }

    private static byte[] decode(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(
                    MfaErrorCodes.MFA_WEBAUTHN_REQUEST_INVALID, field + " must not be blank");
        }
        try {
            return Base64Url.decode(value.strip());
        } catch (IllegalArgumentException e) {
            throw new ValidationException(
                    MfaErrorCodes.MFA_WEBAUTHN_REQUEST_INVALID, field + " must be base64url", e);
        }
    }

    private static MfaVerificationException assertionInvalid() {
        return new MfaVerificationException(MfaErrorCodes.MFA_ASSERTION_INVALID, MfaFactor.WEBAUTHN);
    }

    private static void requireAccountId(long accountId) {
        if (accountId <= 0) {
            throw new IllegalArgumentException("accountId must be positive but was " + accountId);
        }
    }

    private static String requireAccountName(String accountName) {
        if (accountName == null || accountName.isBlank()) {
            throw new IllegalArgumentException("accountName must not be blank");
        }
        return accountName.strip();
    }

    private static String requireCredentialName(String credentialName) {
        if (credentialName == null || credentialName.isBlank()) {
            throw new ValidationException(
                    MfaErrorCodes.MFA_CREDENTIAL_NAME_INVALID, "credential name must not be blank");
        }
        return credentialName.strip();
    }
}