package cn.tolim.brainid.interactive;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public final class SignViews {

    private SignViews() {
    }

    public record Envelope<T>(int code, String message, T data) {

        public static <T> Envelope<T> success(T data) {
            return new Envelope<>(0, null, data);
        }

        public static <T> Envelope<T> success() {
            return new Envelope<>(0, null, null);
        }

        public static <T> Envelope<T> failure(String message) {
            return new Envelope<>(2, message, null);
        }
    }

    public record InstitutionSummary(
            String id,
            String name,
            String fullName,
            String division,
            String country,
            String region,
            String locality,
            String street,
            String address,
            String contact,
            String postalCode,
            String phone,
            String fax,
            String email,
            String description,
            String logo,
            String domain,
            String frontTitle,
            String consoleDomain,
            String consoleTitle,
            String defaultUri) {
    }

    public record LoginOptions(
            InstitutionSummary inst,
            String captcha,
            String state,
            boolean mfaEnabled,
            boolean phoneLoginEnabled,
            List<String> socialProviders,
            boolean qrEnabled) {
    }

    public record OtpRequest(String mobile, String state) {
    }

    public record OrgResolution(String orgId, String orgName, String domain) {
    }

    public record PasswordResetRequest(String account, String state) {
    }

    public record PasswordResetConfirm(
            String account,
            String code,
            String password,
            String confirmPassword,
            String state) {
    }

    public record LoginRequest(
            String congress,
            String username,
            String password,
            String state,
            String captcha,
            String otpCaptcha,
            String remeberMe,
            String authType,
            String jwtToken,
            String onlineTicket,
            String provider,
            String code,
            String message,
            String instId,
            List<String> grantedAuthority,
            String mobile,
            String recoveryCode) {
    }

    public record Token(
            int twoFactor,
            String ticket,
            String type,
            String token,
            @JsonIgnore
            String refreshToken,
            @JsonProperty("expired") int expiresIn,
            String remeberMe,
            String id,
            String name,
            String username,
            String displayName,
            String email,
            String instId,
            String instName,
            int passwordSetType,
            List<String> authorities,
            String orgId,
            String orgName) {
    }
}
