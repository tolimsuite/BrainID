package cn.tolim.brainid.authentication.mfa.webauthn;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.crypto.signature.RsaPublicKeyJwk;
import com.webauthn4j.converter.AttestationObjectConverter;
import com.webauthn4j.converter.AuthenticatorDataConverter;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.data.attestation.AttestationObject;
import com.webauthn4j.data.attestation.authenticator.AAGUID;
import com.webauthn4j.data.attestation.authenticator.AttestedCredentialData;
import com.webauthn4j.data.attestation.authenticator.AuthenticatorData;
import com.webauthn4j.data.attestation.authenticator.RSACOSEKey;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.data.attestation.statement.NoneAttestationStatement;
import com.webauthn4j.data.extension.authenticator.AuthenticationExtensionAuthenticatorOutput;
import com.webauthn4j.data.extension.authenticator.RegistrationExtensionAuthenticatorOutput;

final class WebAuthnTestAuthenticator {

    private static final int RSA_KEY_BITS = 2048;

    private final CryptoFacade crypto;
    private final ObjectConverter objectConverter;
    private final String rpId;
    private final String origin;
    private final boolean userVerification;
    private final String rsaKeyId;
    private final RSACOSEKey coseKey;

    WebAuthnTestAuthenticator(
            CryptoFacade crypto, ObjectConverter objectConverter, String rpId, String origin, boolean userVerification) {
        this.crypto = crypto;
        this.objectConverter = objectConverter;
        this.rpId = rpId;
        this.origin = origin;
        this.userVerification = userVerification;
        this.rsaKeyId = crypto.signatures().createRsaKey(RSA_KEY_BITS);
        this.coseKey = coseKey(crypto.signatures().publicKeyJwk(rsaKeyId));
    }

    WebAuthnRegistrationResponse registration(String challenge, byte[] credentialId, long signCount) {
        return registration(challenge, challenge, credentialId, signCount);
    }

    WebAuthnRegistrationResponse registration(
            String challenge, String clientDataChallenge, byte[] credentialId, long signCount) {
        byte flags = (byte) (AuthenticatorData.BIT_UP | AuthenticatorData.BIT_AT);
        if (userVerification) {
            flags |= AuthenticatorData.BIT_UV;
        }
        AttestedCredentialData attestedCredentialData =
                new AttestedCredentialData(AAGUID.ZERO, credentialId, coseKey);
        AuthenticatorData<RegistrationExtensionAuthenticatorOutput> authenticatorData =
                new AuthenticatorData<>(rpIdHash(), flags, signCount, attestedCredentialData);
        AttestationObject attestationObject = new AttestationObject(authenticatorData, new NoneAttestationStatement());
        byte[] attestationObjectBytes = new AttestationObjectConverter(objectConverter).convertToBytes(attestationObject);
        byte[] clientDataJson = clientData("webauthn.create", clientDataChallenge);
        return new WebAuthnRegistrationResponse(
                base64Url(credentialId), base64Url(clientDataJson), base64Url(attestationObjectBytes), List.of("internal"));
    }

    WebAuthnAuthenticationResponse authentication(
            String challenge, byte[] credentialId, long signCount, byte[] userHandle) {
        byte flags = AuthenticatorData.BIT_UP;
        if (userVerification) {
            flags |= AuthenticatorData.BIT_UV;
        }
        AuthenticatorData<AuthenticationExtensionAuthenticatorOutput> authenticatorData =
                new AuthenticatorData<>(rpIdHash(), flags, signCount);
        byte[] authenticatorDataBytes = new AuthenticatorDataConverter(objectConverter).convert(authenticatorData);
        byte[] clientDataJson = clientData("webauthn.get", challenge);
        byte[] signedData = concat(authenticatorDataBytes, crypto.digests().sha256(clientDataJson));
        byte[] signature = crypto.signatures().sign(rsaKeyId, signedData);
        return new WebAuthnAuthenticationResponse(
                base64Url(credentialId),
                base64Url(clientDataJson),
                base64Url(authenticatorDataBytes),
                base64Url(signature),
                userHandle == null ? null : base64Url(userHandle));
    }

    WebAuthnAuthenticationResponse corruptSignature(WebAuthnAuthenticationResponse response) {
        byte[] signature = Base64.getUrlDecoder().decode(response.signature());
        signature[0] ^= 0x01;
        return new WebAuthnAuthenticationResponse(
                response.credentialId(),
                response.clientDataJson(),
                response.authenticatorData(),
                base64Url(signature),
                response.userHandle());
    }

    WebAuthnRegistrationResponse replacePresentedCredentialId(
            WebAuthnRegistrationResponse response, byte[] presentedCredentialId) {
        return new WebAuthnRegistrationResponse(
                base64Url(presentedCredentialId),
                response.clientDataJson(),
                response.attestationObject(),
                response.transports());
    }

    static byte[] accountHandle(long accountId) {
        return ByteBuffer.allocate(Long.BYTES).putLong(accountId).array();
    }

    static String base64Url(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private byte[] rpIdHash() {
        return crypto.digests().sha256(rpId.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] clientData(String type, String challenge) {
        String json = "{\"type\":\"" + type + "\",\"challenge\":\"" + challenge
                + "\",\"origin\":\"" + origin + "\",\"crossOrigin\":false}";
        return json.getBytes(StandardCharsets.UTF_8);
    }

    private static RSACOSEKey coseKey(RsaPublicKeyJwk jwk) {
        Objects.requireNonNull(jwk, "jwk must not be null");
        byte[] modulus = Base64.getUrlDecoder().decode(jwk.modulus());
        byte[] exponent = Base64.getUrlDecoder().decode(jwk.exponent());
        return new RSACOSEKey(
                new byte[0], COSEAlgorithmIdentifier.RS256, List.of(), modulus, exponent);
    }

    private static byte[] concat(byte[] left, byte[] right) {
        byte[] concatenated = new byte[left.length + right.length];
        System.arraycopy(left, 0, concatenated, 0, left.length);
        System.arraycopy(right, 0, concatenated, left.length, right.length);
        return concatenated;
    }
}