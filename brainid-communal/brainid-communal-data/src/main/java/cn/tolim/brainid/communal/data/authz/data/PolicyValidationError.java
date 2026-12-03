package cn.tolim.brainid.communal.data.authz.data;

public record PolicyValidationError(String field, String message) {

    public PolicyValidationError {
        if (field == null || field.isBlank()) {
            throw new IllegalArgumentException("field must not be null or blank");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message must not be null or blank");
        }
    }
}
