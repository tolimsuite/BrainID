package cn.tolim.brainid.synchronizer.dingtalk.model;

public record DingTalkUserQuery(
        long departmentId,
        long cursor,
        int size,
        String language,
        String orderField) {

    public DingTalkUserQuery {
        if (departmentId < 1) {
            throw new IllegalArgumentException(
                    "departmentId must be positive but was " + departmentId);
        }
        if (cursor < 0) {
            throw new IllegalArgumentException("cursor must not be negative but was " + cursor);
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("size must be between 1 and 100 but was " + size);
        }
        if (language == null || language.isBlank()) {
            throw new IllegalArgumentException("language must not be blank");
        }
        if (orderField == null || orderField.isBlank()) {
            throw new IllegalArgumentException("orderField must not be blank");
        }
    }
}