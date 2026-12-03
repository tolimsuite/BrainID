package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSubject;

public record AuthorizationSubjectView(
        String userId,
        String username,
        String displayName,
        String departmentId,
        String instId) {

    public static AuthorizationSubjectView from(AuthorizationSubject subject) {
        return new AuthorizationSubjectView(
                subject.userId(),
                subject.username(),
                subject.displayName(),
                subject.departmentId(),
                subject.instId());
    }
}
