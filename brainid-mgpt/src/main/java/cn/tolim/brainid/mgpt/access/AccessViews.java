package cn.tolim.brainid.mgpt.access;

public final class AccessViews {

    private AccessViews() {
    }

    public record AccessView(
            String id,
            String groupId,
            String groupName,
            String appId,
            String appName,
            String instId,
            String instName,
            String iconBase64) {
    }

    public record AccessQuery(
            String id,
            String groupId,
            String groupName,
            String appId,
            String appName,
            Integer pageNumber,
            Integer pageSize,
            String sortKey,
            String sortOrder,
            Integer rows,
            Integer startRow) {
    }

    public record AccessRequest(
            String groupId,
            String appId) {
    }
}