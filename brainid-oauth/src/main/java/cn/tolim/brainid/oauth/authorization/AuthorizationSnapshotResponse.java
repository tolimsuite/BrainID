package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSnapshot;

import java.util.List;

public record AuthorizationSnapshotResponse(
        String appId,
        String appName,
        AccessMode accessMode,
        List<String> permissions,
        List<AuthorizationGrantSourceView> roles,
        List<AuthorizationGrantSourceView> groups,
        List<AuthorizationDatasetView> datasets,
        AuthorizationVersionView version,
        boolean truncated) {

    public static AuthorizationSnapshotResponse from(AuthorizationSnapshot snapshot) {
        return new AuthorizationSnapshotResponse(
                snapshot.appId(),
                snapshot.appName(),
                snapshot.accessMode(),
                snapshot.permissions(),
                snapshot.roles().stream().map(AuthorizationGrantSourceView::from).toList(),
                snapshot.groups().stream().map(AuthorizationGrantSourceView::from).toList(),
                snapshot.datasets().stream().map(AuthorizationDatasetView::from).toList(),
                AuthorizationVersionView.from(snapshot.version()),
                snapshot.truncated());
    }
}
