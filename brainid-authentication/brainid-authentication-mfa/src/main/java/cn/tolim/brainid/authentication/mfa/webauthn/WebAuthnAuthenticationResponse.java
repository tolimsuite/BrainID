package cn.tolim.brainid.authentication.mfa.webauthn;

public record WebAuthnAuthenticationResponse(
        String credentialId,
        String clientDataJson,
        String authenticatorData,
        String signature,
        String userHandle) {
}