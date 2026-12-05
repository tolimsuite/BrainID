package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.data.authorization.ConsoleRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class PolicyViews {

    private PolicyViews() {
    }

    public record PolicyView(
            String id,
            String ptype,
            String v0,
            String v1,
            String v2,
            String v3,
            String v4,
            String v5,
            String conditionExpr,
            String createdBy,
            Instant createdDate) {
    }

    public record PolicyCreateRequest(
            @NotBlank String ptype,
            @NotBlank String v0,
            @NotBlank String v1,
            @NotBlank String v2,
            String v3,
            String v4,
            String v5,
            String conditionExpr) {
    }

    public record EnforceRequest(
            @NotBlank String sub,
            @NotBlank String dom,
            @NotBlank String obj,
            @NotBlank String act,
            Map<String, Object> context) {
    }

    public record EnforceResult(boolean allowed) {
    }

    public record SubjectRolesView(String subject, List<String> roles) {
    }

    public record SubjectObjectsView(String subject, String domain, List<String> objects) {
    }

    public record SubjectActionsView(
            String subject, String domain, String object, List<String> actions) {
    }

    public record ConsoleMemberView(
            String id,
            String userId,
            String username,
            String displayName,
            ConsoleRole role,
            String scopeId) {
    }

    public record ConsoleMemberCreateRequest(
            @NotBlank String userId,
            @NotNull ConsoleRole role,
            @NotBlank String scopeId) {
    }
}