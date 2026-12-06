package cn.tolim.brainid.sso.sessionapi;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Date;
import java.util.List;

public final class SessionApiViews {

    private SessionApiViews() {
    }

    public record CreateRequest(
            @Size(max = 128) String userId) {
    }

    public record Created(
            String sessionId,
            String sessionToken,
            Instant expiresAt) {
    }

    public record ChallengeRequest(
            @NotBlank
            @Pattern(regexp = "password|totp|email_otp|sms_otp") String factor,
            @Size(max = 320) String username,
            @Size(max = 256) String password) {
    }

    public record Challenge(
            String sessionId,
            String factor,
            String status,
            Instant expiresAt) {
    }

    public record SubmitRequest(
            @Pattern(regexp = "\\d{4,10}") String code) {
    }

    public record Factor(
            String factor,
            String status) {
    }

    public record SessionView(
            String sessionId,
            String status,
            String userId,
            String username,
            Instant expiresAt,
            List<Factor> factors) {
    }

    public record Established(
            String sessionId,
            String userId,
            String username,
            String displayName,
            Instant expiresAt,
            int twoFactor,
            String stepUpToken) {
    }

    public record SessionSummary(
            String sessionId,
            String userId,
            String username,
            String displayName,
            Date loginTime) {
    }

    public record SessionPage(
            int page,
            int size,
            long total,
            int totalPages,
            List<SessionSummary> items) {
    }
}