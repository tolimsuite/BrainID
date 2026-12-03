package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;

import java.time.OffsetDateTime;
import java.util.List;

public record AuthorizationCheckResponse(
        boolean allowed,
        DecisionMode mode,
        AuthorizationSubjectView subject,
        AuthorizationApplicationView application,
        List<AuthorizationResultView> results,
        AuthorizationVersionView version,
        OffsetDateTime evaluatedAt) {

    public static AuthorizationCheckResponse from(DecisionResult result) {
        return new AuthorizationCheckResponse(
                result.allowed(),
                result.mode(),
                AuthorizationSubjectView.from(result.subject()),
                AuthorizationApplicationView.from(result.application()),
                result.results().stream().map(AuthorizationResultView::from).toList(),
                AuthorizationVersionView.from(result.version()),
                result.evaluatedAt());
    }
}
