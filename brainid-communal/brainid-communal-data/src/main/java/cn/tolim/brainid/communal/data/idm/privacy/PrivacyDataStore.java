package cn.tolim.brainid.communal.data.idm.privacy;

import java.util.List;

public interface PrivacyDataStore {

    List<LoginSessionSummary> recentSessions(String instId, String userId, int limit);

    AuditSummary auditSummary(String instId, String userId, int typeLimit);
}