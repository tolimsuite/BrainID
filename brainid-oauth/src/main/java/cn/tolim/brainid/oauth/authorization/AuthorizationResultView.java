package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.DecisionItemResult;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;

import java.util.List;

public record AuthorizationResultView(
        String code,
        boolean allowed,
        List<DecisionReason> reasons,
        List<AuthorizationGrantSourceView> sources,
        AuthorizationDataObligationView data) {

    public static AuthorizationResultView from(DecisionItemResult result) {
        return new AuthorizationResultView(
                result.code(),
                result.allowed(),
                result.reasons(),
                result.sources().stream().map(AuthorizationGrantSourceView::from).toList(),
                result.data() == null
                        ? null
                        : AuthorizationDataObligationView.from(result.data()));
    }
}
