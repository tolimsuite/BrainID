package cn.tolim.brainid.communal.data.idm.privacy;

import java.time.Instant;
import java.util.List;

public record UserPrivacyExport(
        Instant generatedAt,
        Profile profile,
        List<SocialBinding> socialBindings,
        List<PasskeyMetadata> passkeys,
        List<SessionSummary> sessions,
        AuditSummary auditSummary,
        List<RequestSummary> privacyRequests) {

    public record Profile(
            String id,
            String username,
            String displayName,
            String nickName,
            String givenName,
            String familyName,
            String email,
            String mobile,
            String userType,
            String employeeNumber,
            String departmentId,
            String department,
            String jobTitle,
            String orgId,
            String locale,
            String timeZone,
            String preferredLanguage,
            int status,
            Instant createdDate,
            Instant lastLoginTime) {
    }

    public record SocialBinding(
            String provider,
            String providerName,
            Instant createdDate) {
    }

    public record PasskeyMetadata(
            String displayName,
            String deviceType,
            Instant createdDate,
            Instant lastUsedDate,
            int status) {
    }

    public record SessionSummary(
            Instant loginTime,
            Instant logoutTime,
            String sourceIp,
            String browser,
            String platform,
            String provider,
            int sessionStatus) {
    }

    public record RequestSummary(
            String type,
            String status,
            Instant requestedDate,
            Instant completedDate) {
    }
}