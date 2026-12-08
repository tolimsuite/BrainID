package cn.tolim.brainid.authentication.mfa.webauthn;

import java.util.Set;
import java.util.stream.Collectors;

import com.webauthn4j.converter.AttestationObjectConverter;
import com.webauthn4j.converter.CollectedClientDataConverter;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.credential.CredentialRecord;
import com.webauthn4j.credential.CredentialRecordImpl;
import com.webauthn4j.data.AuthenticatorTransport;
import com.webauthn4j.data.attestation.AttestationObject;
import com.webauthn4j.data.attestation.authenticator.AuthenticatorData;
import com.webauthn4j.data.client.CollectedClientData;
import com.webauthn4j.data.extension.authenticator.RegistrationExtensionAuthenticatorOutput;
import com.webauthn4j.data.extension.client.AuthenticationExtensionsClientOutputs;

public final class WebAuthnCredentialConverter {

    private final AttestationObjectConverter attestationObjects;
    private final CollectedClientDataConverter clientData;

    public WebAuthnCredentialConverter(ObjectConverter objectConverter) {
        this.attestationObjects = new AttestationObjectConverter(objectConverter);
        this.clientData = new CollectedClientDataConverter(objectConverter);
    }

    public WebAuthnCredentialRecord toStoredRecord(
            AttestationObject attestationObject,
            CollectedClientData collectedClientData,
            Set<AuthenticatorTransport> transports) {
        AuthenticatorData<RegistrationExtensionAuthenticatorOutput> authenticatorData =
                attestationObject.getAuthenticatorData();
        return new WebAuthnCredentialRecord(
                Base64Url.encode(attestationObjects.convertToBytes(attestationObject)),
                Base64Url.encode(clientData.convertToBytes(collectedClientData)),
                transports.stream().map(AuthenticatorTransport::getValue).sorted().toList(),
                authenticatorData.isFlagUV(),
                authenticatorData.isFlagBE(),
                authenticatorData.isFlagBS());
    }

    public CredentialRecord toCredentialRecord(WebAuthnCredentialRecord stored, long signCount) {
        AttestationObject attestationObject = attestationObjects.convert(Base64Url.decode(stored.attestationObject()));
        CollectedClientData collectedClientData = clientData.convert(Base64Url.decode(stored.clientDataJson()));
        CredentialRecordImpl record = new CredentialRecordImpl(
                attestationObject,
                collectedClientData,
                new AuthenticationExtensionsClientOutputs<>(),
                transports(stored));
        record.setCounter(signCount);
        return record;
    }

    private static Set<AuthenticatorTransport> transports(WebAuthnCredentialRecord stored) {
        return stored.transports().stream()
                .map(AuthenticatorTransport::create)
                .collect(Collectors.toUnmodifiableSet());
    }
}