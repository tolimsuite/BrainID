package cn.tolim.brainid.mgpt.session;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.Date;

public final class SessionViews {

    private SessionViews() {
    }

    public record SessionQuery(
            String id,
            String sessionId,
            String userId,
            String username,
            String displayName,
            String loginType,
            String message,
            String code,
            String provider,
            String sourceIp,
            String country,
            String province,
            String city,
            String location,
            String browser,
            String platform,
            String application,
            String startDate,
            String endDate,
            Integer sessionStatus,
            Integer pageNumber,
            Integer pageSize,
            String sortKey,
            String sortOrder,
            Integer rows,
            Integer startRow) {
    }

    public record HistoryLoginView(
            String id,
            String sessionId,
            String userId,
            String username,
            String displayName,
            String loginType,
            String message,
            String code,
            String provider,
            String sourceIp,
            String country,
            String province,
            String city,
            String location,
            String browser,
            String platform,
            String application,
            Date loginTime,
            Date logoutTime,
            String startDate,
            String endDate,
            int sessionStatus,
            String instId,
            String instName) {
    }

    public record SessionPolicyView(
            String id,
            int maxConcurrent,
            long idleTimeoutSeconds,
            long absoluteTimeoutSeconds,
            int status,
            String createdBy,
            Instant createdDate,
            String modifiedBy,
            Instant modifiedDate) {
    }

    public record SessionPolicyRequest(
            @NotNull @Min(1) @Max(1000) Integer maxConcurrent,
            @NotNull @Min(60) @Max(86400) Integer idleTimeoutSeconds,
            @NotNull @Min(60) @Max(2592000) Integer absoluteTimeoutSeconds,
            @Min(0) @Max(1) Integer status) {
    }

    public record SessionPolicySummary(
            int maxConcurrent,
            long idleTimeoutSeconds,
            long absoluteTimeoutSeconds,
            boolean overridden) {
    }
}
