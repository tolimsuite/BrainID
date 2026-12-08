package cn.tolim.brainid.synchronizer.feishu.model;

public record FeishuDepartment(String openDepartmentId) {

    public FeishuDepartment {
        if (openDepartmentId == null || openDepartmentId.isBlank()) {
            throw new IllegalArgumentException("openDepartmentId must not be blank");
        }
    }
}