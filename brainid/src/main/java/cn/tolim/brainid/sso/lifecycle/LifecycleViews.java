package cn.tolim.brainid.sso.lifecycle;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class LifecycleViews {

    private LifecycleViews() {
    }

    public record InvitationValidation(
            String email,
            String orgId,
            String orgName,
            Instant expires,
            boolean valid) {
    }

    public record InvitationAcceptance(
            @NotBlank @Size(max = 512) String token,
            @NotBlank @Size(min = 8, max = 128) String password,
            @Size(max = 200) String displayName) {
    }

    public record AcceptedAccount(
            String id,
            String username,
            String email,
            String displayName,
            String orgId) {
    }

    public record CodeVerification(
            @NotBlank @Pattern(regexp = "\\d{6}") String code) {
    }

    public record CodeIssued(
            Instant expires,
            long resendAfterSeconds) {
    }

    public record VerificationState(
            String channel,
            String destination,
            boolean verified) {
    }
}