package cn.tolim.brainid.mgpt.session;

import java.util.Date;

public final class SessionViews {

    private SessionViews() {
    }

    public record SessionQuery(
            String id,
            String sessionId,
            String userId,
            String username,
            String displayName,
            String loginType,
            String message,
            String code,
            String provider,
            String sourceIp,
            String country,
            String province,
            String city,
            String location,
            String browser,
            String platform,
            String application,
            String startDate,
            String endDate,
            Integer sessionStatus,
            Integer pageNumber,
            Integer pageSize,
            String sortKey,
            String sortOrder,
            Integer rows,
            Integer startRow) {
    }

    public record HistoryLoginView(
            String id,
            String sessionId,
            String userId,
            String username,
            String displayName,
            String loginType,
            String message,
            String code,
            String provider,
            String sourceIp,
            String country,
            String province,
            String city,
            String location,
            String browser,
            String platform,
            String application,
            Date loginTime,
            Date logoutTime,
            String startDate,
            String endDate,
            int sessionStatus,
            String instId,
            String instName) {
    }
}
