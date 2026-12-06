package cn.tolim.brainid.mgpt.governance;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class GovernanceViews {

    private GovernanceViews() {
    }

    public record SodRuleView(
            String id,
            String name,
            String roleA,
            String roleB,
            String severity,
            int status,
            String createdBy,
            Instant createdDate) {
    }

    public record SodRuleRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 45) String roleA,
            @NotBlank @Size(max = 45) String roleB,
            @NotBlank @Size(max = 16) String severity,
            @Min(0) @Max(1) Integer status) {
    }

    public record SodViolationView(
            String ruleId,
            String ruleName,
            String severity,
            String userId,
            String username,
            String displayName,
            String roleA,
            String roleB) {
    }

    public record AccessReviewView(
            String id,
            String name,
            String status,
            Instant dueDate,
            String createdBy,
            Instant createdDate,
            Instant closedDate) {
    }

    public record AccessReviewRequest(
            @NotBlank @Size(max = 100) String name,
            Instant dueDate,
            @NotBlank @Size(max = 45) String appId,
            List<@NotBlank @Size(max = 45) String> roleIds) {
    }

    public record AccessReviewItemView(
            String id,
            String userId,
            String username,
            String displayName,
            String roleId,
            String roleName,
            String decision,
            String reviewer,
            Instant decidedDate,
            String detail) {
    }

    public record ReviewDecisionRequest(
            @NotBlank @Size(max = 16) String decision) {
    }
}