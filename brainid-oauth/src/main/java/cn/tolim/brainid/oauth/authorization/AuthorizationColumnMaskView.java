package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.ColumnMask;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMaskStrategy;

public record AuthorizationColumnMaskView(
        String column,
        ColumnMaskStrategy strategy,
        Integer keepPrefix,
        Integer keepSuffix,
        String mask) {

    public static AuthorizationColumnMaskView from(ColumnMask columnMask) {
        return new AuthorizationColumnMaskView(
                columnMask.column(),
                columnMask.strategy(),
                columnMask.keepPrefix(),
                columnMask.keepSuffix(),
                columnMask.mask());
    }
}
