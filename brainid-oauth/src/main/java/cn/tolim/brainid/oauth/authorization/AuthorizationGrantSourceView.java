package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.GrantSource;
import cn.tolim.brainid.communal.data.authz.decision.SourceType;

public record AuthorizationGrantSourceView(
        SourceType type,
        String id,
        String code,
        String name) {

    public static AuthorizationGrantSourceView from(GrantSource source) {
        return new AuthorizationGrantSourceView(
                source.type(),
                source.id(),
                source.code(),
                source.name());
    }
}
