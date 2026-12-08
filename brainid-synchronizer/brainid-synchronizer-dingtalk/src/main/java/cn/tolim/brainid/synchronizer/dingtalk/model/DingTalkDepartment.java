package cn.tolim.brainid.synchronizer.dingtalk.model;

public record DingTalkDepartment(long departmentId) {

    public DingTalkDepartment {
        if (departmentId < 1) {
            throw new IllegalArgumentException(
                    "departmentId must be positive but was " + departmentId);
        }
    }
}