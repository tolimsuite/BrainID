package cn.tolim.brainid.synchronizer.dingtalk.source;

public record DingTalkSyncCursor(String runId, int departmentIndex, long userCursor) {

    public DingTalkSyncCursor {
        if (runId == null || runId.isBlank()) {
            throw new IllegalArgumentException("runId must not be blank");
        }
        if (departmentIndex < 0) {
            throw new IllegalArgumentException(
                    "departmentIndex must not be negative but was " + departmentIndex);
        }
        if (userCursor < 0) {
            throw new IllegalArgumentException("userCursor must not be negative but was " + userCursor);
        }
    }
}