package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;
import cn.tolim.brainid.communal.data.authz.decision.RowFilterNode;

import java.util.List;

public record AuthorizationRowFilterView(
        List<AuthorizationRowFilterView> all,
        List<AuthorizationRowFilterView> any,
        String field,
        FilterOperator op,
        List<String> values) {

    public static AuthorizationRowFilterView from(RowFilterNode node) {
        return new AuthorizationRowFilterView(
                node.all() == null
                        ? null
                        : node.all().stream().map(AuthorizationRowFilterView::from).toList(),
                node.any() == null
                        ? null
                        : node.any().stream().map(AuthorizationRowFilterView::from).toList(),
                node.field(),
                node.op(),
                node.values() == null
                        ? null
                        : node.values().stream()
                                .map(value -> value.value())
                                .toList());
    }
}
