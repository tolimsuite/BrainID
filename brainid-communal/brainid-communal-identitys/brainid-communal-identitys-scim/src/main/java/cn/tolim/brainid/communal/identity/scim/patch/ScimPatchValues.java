package cn.tolim.brainid.communal.identity.scim.patch;

import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

final class ScimPatchValues {

    private ScimPatchValues() {
    }

    static String text(ScimPatch.Operation operation) {
        JsonNode value = operation.value();
        if (value == null || !value.isString()) {
            throw ScimPatchException.invalidValue(
                    "A text value is required for path " + operation.path());
        }
        return value.asString();
    }

    static String textOrAttribute(ScimPatch.Operation operation) {
        JsonNode value = operation.value();
        if (value == null) {
            throw ScimPatchException.invalidValue(
                    "A value is required for path " + operation.path());
        }
        if (value.isString()) {
            return value.asString();
        }
        JsonNode nested = value.get("value");
        if (nested != null && nested.isString()) {
            return nested.asString();
        }
        throw ScimPatchException.invalidValue(
                "A text value is required for path " + operation.path());
    }

    static boolean bool(ScimPatch.Operation operation) {
        JsonNode value = operation.value();
        if (value == null || !value.isBoolean()) {
            throw ScimPatchException.invalidValue(
                    "A boolean value is required for path " + operation.path());
        }
        return value.asBoolean();
    }

    static int status(ScimPatch.Operation operation) {
        JsonNode value = operation.value();
        if (value == null || !value.isIntegralNumber()) {
            throw ScimPatchException.invalidValue(
                    "An integer status is required for path " + operation.path());
        }
        int status = value.asInt();
        if (status < 1 || status > 9) {
            throw ScimPatchException.invalidValue("Unsupported status value: " + status);
        }
        return status;
    }

    static List<JsonNode> nodes(ScimPatch.Operation operation) {
        JsonNode value = operation.value();
        if (value == null) {
            throw ScimPatchException.invalidValue(
                    "A value is required for path " + operation.path());
        }
        if (!value.isArray()) {
            return List.of(value);
        }
        List<JsonNode> nodes = new ArrayList<>();
        value.values().forEach(nodes::add);
        return nodes;
    }

    static String memberValue(JsonNode node, String path) {
        if (node.isString()) {
            return node.asString();
        }
        JsonNode value = node.get("value");
        if (value != null && value.isString()) {
            return value.asString();
        }
        throw ScimPatchException.invalidValue("A member value is required for path " + path);
    }

    static String optionalText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.isString() ? value.asString() : null;
    }

    static boolean optionalBoolean(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.isBoolean() && value.asBoolean();
    }
}