package cn.tolim.brainid.sso.uc;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class UcViews {

    private UcViews() {
    }

    public record Profile(
            String username,
            String email,
            String mobile,
            String picture,
            String displayName,
            String nickName,
            String givenName,
            String familyName,
            String webSite,
            String locale,
            String timeZone,
            String preferredLanguage) {
    }

    public record AvatarUpdate(
            @NotBlank @Size(max = 300000) String image) {
    }

    public record ProfileUpdate(
            @Size(max = 200) String displayName,
            @Size(max = 200) String nickName,
            @Size(max = 100) String givenName,
            @Size(max = 100) String familyName,
            @Size(max = 200) String webSite,
            @Size(max = 20) String locale,
            @Size(max = 64) String timeZone,
            @Size(max = 20) String preferredLanguage) {
    }

    public record PasswordChange(
            @NotBlank String oldPassword,
            @NotBlank @Size(min = 8, max = 128) String newPassword,
            @NotBlank String confirmPassword) {
    }

    public record MfaStatus(
            boolean totpEnabled,
            int digits,
            int period,
            String issuer,
            boolean hotpEnabled,
            int recoveryRemaining,
            List<String> supported) {
    }

    public record MfaSetup(
            String secret,
            String otpauthUri) {
    }

    public record MfaHotpSetup(
            String secret,
            String otpauthUri,
            long counter) {
    }

    public record MfaBind(
            @NotBlank String secret,
            @NotBlank String code,
            @NotBlank String password) {
    }

    public record MfaReauth(
            @NotBlank String password) {
    }

    public record RecoveryStatus(int remaining) {
    }

    public record RecoveryCodes(List<String> codes) {
    }

    public record PasskeyView(
            String id,
            String credentialId,
            String displayName,
            String deviceType,
            long signatureCount,
            String createdDate,
            String lastUsedDate) {
    }

    public record PasskeyRegistrationOptions(
            String challenge,
            String challengeId,
            long timeout,
            String attestation,
            RelyingParty rp,
            UserHandle user,
            List<CredentialParameter> pubKeyCredParams,
            AuthenticatorSelection authenticatorSelection,
            List<CredentialDescriptor> excludeCredentials) {
    }

    public record RelyingParty(String name, String id) {
    }

    public record UserHandle(String id, String name, String displayName) {
    }

    public record CredentialParameter(String type, long alg) {
    }

    public record AuthenticatorSelection(
            String authenticatorAttachment,
            String userVerification,
            boolean requireResidentKey) {
    }

    public record CredentialDescriptor(String type, String id) {
    }

    public record PasskeyRename(
            @NotBlank @Size(max = 100) String displayName) {
    }

    public record PasskeyRegistrationFinish(
            @NotBlank String challengeId,
            @NotBlank String credentialId,
            @NotBlank String attestationObject,
            @NotBlank String clientDataJSON) {
    }

    public record Socials(
            List<String> providers,
            List<SocialBinding> bindings) {
    }

    public record SocialBinding(
            String id,
            String provider,
            String socialUserId) {
    }

    public record SocialAuthorize(String authorizeUrl) {
    }

    public record OauthApprovalView(
            String clientId,
            String appName,
            String iconBase64,
            List<String> scopes,
            String approvalPrompt) {
    }

    public record ApprovalSubmit(
            boolean approved,
            List<String> scopes) {
    }
}