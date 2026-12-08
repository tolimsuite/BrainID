package cn.tolim.brainid.synchronizer.feishu.source;

public record FeishuSyncCursor(String runId, int departmentIndex, String pageToken) {

    public FeishuSyncCursor {
        if (runId == null || runId.isBlank()) {
            throw new IllegalArgumentException("runId must not be blank");
        }
        if (departmentIndex < 0) {
            throw new IllegalArgumentException(
                    "departmentIndex must not be negative but was " + departmentIndex);
        }
        if (pageToken != null && pageToken.isBlank()) {
            throw new IllegalArgumentException("pageToken must not be blank when present");
        }
    }
}