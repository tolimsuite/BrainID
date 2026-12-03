package cn.tolim.brainid.mgpt.history;

import java.util.Date;

public final class HistoryViews {

    private HistoryViews() {
    }

    public record HistoryQuery(
            String id,
            String sessionId,
            String userId,
            String username,
            String displayName,
            String topic,
            String sourceId,
            String sourceName,
            String objectId,
            String objectName,
            String result,
            String startDate,
            String endDate,
            Integer pageNumber,
            Integer pageSize,
            String sortKey,
            String sortOrder,
            Integer rows,
            Integer startRow) {
    }

    public record ConnectorHistory(
            String id,
            String conName,
            String topic,
            String actionType,
            String sourceId,
            String sourceName,
            String objectId,
            String objectName,
            String description,
            Date syncTime,
            String result,
            String startDate,
            String endDate,
            String instId,
            String instName) {
    }

    public record LoginAppsHistory(
            String id,
            String startDate,
            String endDate,
            String sessionId,
            String appId,
            String appName,
            String userId,
            String username,
            String displayName,
            Date loginTime,
            String instId,
            String instName) {
    }

    public record LoginHistory(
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
            String instId,
            String instName) {
    }

    public record SynchronizerHistory(
            String id,
            String syncId,
            String sessionId,
            String syncName,
            String objectId,
            String objectType,
            String objectName,
            Date syncTime,
            String result,
            String startDate,
            String endDate,
            String instId,
            String instName) {
    }

    public record SystemLog(
            String id,
            String topic,
            String message,
            String messageAction,
            String messageResult,
            String userId,
            String username,
            String displayName,
            Date executeTime,
            String jsonCotent,
            String startDate,
            String endDate,
            String instId,
            String instName) {
    }
}
