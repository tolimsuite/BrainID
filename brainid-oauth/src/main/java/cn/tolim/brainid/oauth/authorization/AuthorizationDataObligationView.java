package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.DataObligation;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;

import java.util.List;

public record AuthorizationDataObligationView(
        String dataset,
        DataScope scope,
        AuthorizationRowFilterView rowFilter,
        List<AuthorizationColumnMaskView> columnMasks) {

    public static AuthorizationDataObligationView from(DataObligation data) {
        return new AuthorizationDataObligationView(
                data.dataset(),
                data.scope(),
                data.rowFilter() == null
                        ? null
                        : AuthorizationRowFilterView.from(data.rowFilter()),
                data.columnMasks().stream().map(AuthorizationColumnMaskView::from).toList());
    }
}
