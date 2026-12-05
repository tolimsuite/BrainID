package cn.tolim.brainid.mgpt.risk;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class RiskViews {

    private RiskViews() {
    }

    public record IpRule(
            String id,
            String name,
            String ruleType,
            String cidr,
            int status,
            String description,
            String createdBy,
            Instant createdDate) {
    }

    public record IpRuleRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 8) String ruleType,
            @NotBlank @Size(max = 64) String cidr,
            Integer status,
            @Size(max = 500) String description) {
    }

    public record RateLimit(
            String id,
            String name,
            String scope,
            int limitCount,
            int windowSeconds,
            int status,
            String createdBy,
            Instant createdDate) {
    }

    public record RateLimitRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 32) String scope,
            @Min(1) int limitCount,
            @Min(1) int windowSeconds,
            Integer status) {
    }

    public record Quota(
            String id,
            String quotaKey,
            long maxValue,
            int status,
            String createdBy,
            Instant createdDate) {
    }

    public record QuotaRequest(
            @NotBlank @Size(max = 64) String quotaKey,
            @Min(1) long maxValue,
            Integer status) {
    }

    public record LoginRiskQuery(
            String userId,
            String level,
            LocalDate from,
            LocalDate to,
            Integer page,
            Integer size) {
    }

    public record LoginRisk(
            String id,
            String userId,
            String username,
            String ip,
            int score,
            String level,
            List<String> factors,
            Instant createdDate) {
    }

    public record RiskSummary(
            int days,
            long total,
            List<LevelCount> levels,
            List<FactorCount> topFactors) {
    }

    public record LevelCount(
            String level,
            long count) {
    }

    public record FactorCount(
            String factor,
            long count) {
    }
}