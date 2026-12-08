package cn.tolim.brainid.protocol.scim.patch;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import cn.tolim.brainid.protocol.scim.domain.ScimPatchOp;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOperation;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchTarget;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchValue;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import tools.jackson.databind.JsonNode;

public final class ScimPatchParser {

    public List<ScimPatchOperation> parse(List<ScimPatchInput> inputs) {
        List<ScimPatchOperation> operations = new ArrayList<>();
        for (ScimPatchInput input : inputs) {
            operations.addAll(parseOperation(input));
        }
        if (operations.isEmpty()) {
            throw ScimException.invalidValue("patch request has no operations");
        }
        return List.copyOf(operations);
    }

    private static List<ScimPatchOperation> parseOperation(ScimPatchInput input) {
        ScimPatchOp op = ScimPatchOp.fromName(input.op())
                .orElseThrow(() -> ScimException.invalidValue("unsupported patch op: " + input.op()));
        String path = normalizePath(input.path());
        if (path == null) {
            if (op == ScimPatchOp.REMOVE) {
                throw ScimException.invalidPath("remove requires a path");
            }
            return parsePathless(op, input.value());
        }
        ScimPatchTarget target = ScimPatchTarget.fromPath(path)
                .orElseThrow(() -> ScimException.invalidPath("unsupported patch path: " + input.path()));
        return List.of(parseTargeted(op, target, input.value()));
    }

    private static List<ScimPatchOperation> parsePathless(ScimPatchOp op, JsonNode value) {
        if (value == null || !value.isObject() || value.isEmpty()) {
            throw ScimException.invalidValue("a pathless patch operation requires an object value");
        }
        List<ScimPatchOperation> operations = new ArrayList<>();
        for (String field : value.propertyNames()) {
            ScimPatchTarget target = ScimPatchTarget.fromPath(normalizePath(field))
                    .orElseThrow(() -> ScimException.invalidPath("unsupported patch path: " + field));
            operations.add(parseTargeted(op, target, value.get(field)));
        }
        return operations;
    }

    private static ScimPatchOperation parseTargeted(ScimPatchOp op, ScimPatchTarget target, JsonNode value) {
        if (op == ScimPatchOp.REMOVE) {
            if (value == null || value.isNull()) {
                return new ScimPatchOperation(op, target, new ScimPatchValue.Absent());
            }
            if (target == ScimPatchTarget.MEMBERS) {
                return new ScimPatchOperation(op, target, new ScimPatchValue.MemberValues(memberValues(value)));
            }
            throw ScimException.invalidValue("remove does not accept a value for " + target.pathName());
        }
        if (value == null || value.isNull()) {
            throw ScimException.invalidValue("patch " + op.operationName() + " requires a value for " + target.pathName());
        }
        return switch (target) {
            case ACTIVE -> new ScimPatchOperation(op, target, new ScimPatchValue.BooleanValue(booleanValue(value)));
            case MEMBERS -> new ScimPatchOperation(op, target, new ScimPatchValue.MemberValues(memberValues(value)));
            case USER_NAME, DISPLAY_NAME, EXTERNAL_ID ->
                    new ScimPatchOperation(op, target, new ScimPatchValue.TextValue(textValue(value, target)));
        };
    }

    private static boolean booleanValue(JsonNode value) {
        if (value.isBoolean()) {
            return value.booleanValue();
        }
        if (value.isString()) {
            String text = value.stringValue().strip();
            if ("true".equalsIgnoreCase(text)) {
                return true;
            }
            if ("false".equalsIgnoreCase(text)) {
                return false;
            }
        }
        throw ScimException.invalidValue("active requires a boolean value");
    }

    private static String textValue(JsonNode value, ScimPatchTarget target) {
        if (!value.isString()) {
            throw ScimException.invalidValue(target.pathName() + " requires a string value");
        }
        // a blank string clears the optional attributes displayName and externalId
        return value.stringValue();
    }

    private static List<String> memberValues(JsonNode value) {
        if (value.isArray()) {
            List<String> values = new ArrayList<>();
            for (JsonNode element : value.values()) {
                values.add(memberValue(element));
            }
            return values;
        }
        return List.of(memberValue(value));
    }

    private static String memberValue(JsonNode value) {
        if (value.isObject()) {
            JsonNode memberValue = value.get("value");
            if (memberValue == null || !memberValue.isString() || memberValue.stringValue().isBlank()) {
                throw ScimException.invalidValue("a group member requires a non-blank value");
            }
            return memberValue.stringValue();
        }
        if (value.isString() && !value.stringValue().isBlank()) {
            return value.stringValue();
        }
        throw ScimException.invalidValue("a group member requires a non-blank value");
    }

    private static String normalizePath(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        String normalized = path.strip().toLowerCase(Locale.ROOT);
        int schemaSeparator = normalized.lastIndexOf(':');
        if (schemaSeparator >= 0) {
            normalized = normalized.substring(schemaSeparator + 1).strip();
        }
        return normalized.isEmpty() ? null : normalized;
    }
}