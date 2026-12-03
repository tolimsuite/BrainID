package cn.tolim.brainid.communal.data.authz.data;

import java.util.Set;
import java.util.regex.Pattern;

public enum PolicyConditionSource {
    SUBJECT(Set.of(
            "userId",
            "username",
            "displayName",
            "departmentId",
            "instId",
            "administrator",
            "enabled")),
    RESOURCE(null),
    CONTEXT(Set.of("dataset", "action", "sessionId"));

    private static final Pattern RESOURCE_FIELD =
            Pattern.compile("^(resource\\.)?[a-z][a-zA-Z0-9_]{0,63}$");

    private final Set<String> fields;

    PolicyConditionSource(Set<String> fields) {
        this.fields = fields;
    }

    public boolean supports(String field) {
        if (field == null || field.isBlank()) {
            return false;
        }
        if (fields != null) {
            return fields.contains(field);
        }
        return RESOURCE_FIELD.matcher(field).matches();
    }
}
