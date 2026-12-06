package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.apache.commons.lang3.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

public record MigrationMapping(
        Map<String, String> users,
        Map<String, String> organizations,
        Map<String, String> groups) {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    private static final List<String> USER_FIELDS =
            List.of("username", "email", "displayName", "status", "orgCode");
    private static final List<String> ORGANIZATION_FIELDS =
            List.of("orgCode", "orgName", "parentCode");
    private static final List<String> GROUP_FIELDS = List.of("groupCode", "groupName");

    public static MigrationMapping parse(String json) {
        MigrationMapping mapping;
        try {
            mapping = MAPPER.readValue(json, MigrationMapping.class);
        } catch (JacksonException exception) {
            throw new ValidationException("MIGRATION_MAPPING_INVALID",
                    "The mapping is not valid JSON", exception);
        }
        if (mapping == null) {
            throw new ValidationException("MIGRATION_MAPPING_INVALID", "The mapping is empty");
        }
        Map<String, String> users = normalize(mapping.users());
        Map<String, String> organizations = normalize(mapping.organizations());
        Map<String, String> groups = normalize(mapping.groups());
        if (!users.containsKey("username")) {
            throw new ValidationException("MIGRATION_MAPPING_USERNAME_REQUIRED",
                    "The user mapping must include the username field");
        }
        requireSupported("user", users, USER_FIELDS);
        requireSupported("organization", organizations, ORGANIZATION_FIELDS);
        requireSupported("group", groups, GROUP_FIELDS);
        return new MigrationMapping(users, organizations, groups);
    }

    private static Map<String, String> normalize(Map<String, String> columns) {
        return columns == null ? Map.of() : columns;
    }

    private static void requireSupported(String section, Map<String, String> columns,
                                         List<String> supported) {
        for (Map.Entry<String, String> entry : columns.entrySet()) {
            String field = entry.getKey();
            if (!supported.contains(field)) {
                String detail = "password".equals(field)
                        ? "Passwords are not migrated; imported users receive a generated password."
                        : "Supported fields are " + String.join(", ", supported) + ".";
                throw new ValidationException("MIGRATION_MAPPING_FIELD_UNSUPPORTED",
                        "Unsupported " + section + " mapping field: " + field + ". " + detail);
            }
            if (StringUtils.isBlank(entry.getValue())) {
                throw new ValidationException("MIGRATION_MAPPING_COLUMN_REQUIRED",
                        "A source column is required for the " + section + " field: " + field);
            }
        }
    }
}