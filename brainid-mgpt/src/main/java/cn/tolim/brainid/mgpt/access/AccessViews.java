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
            String iconBase64,
            String subjectType,
            String subjectId,
            int includeDescendants,
            int status) {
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
            Integer startRow,
            String subjectType,
            String subjectId,
            Boolean includeDescendants) {
    }

    public record AccessRequest(
            String groupId,
            String appId,
            String subjectType,
            String subjectId,
            Boolean includeDescendants) {

        public AccessRequest(String groupId, String appId) {
            this(groupId, appId, null, null, null);
        }
    }
}
