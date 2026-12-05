package cn.tolim.brainid.communal.identity.scim.patch;

import com.fasterxml.jackson.annotation.JsonAlias;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public record ScimPatch(
        Set<String> schemas,
        @JsonAlias("Operations") List<Operation> operations) {

    public static final String PATCH_OP_SCHEMA =
            "urn:ietf:params:scim:api:messages:2.0:PatchOp";

    public ScimPatch {
        schemas = schemas == null ? Set.of() : Set.copyOf(schemas);
        operations = operations == null ? List.of() : List.copyOf(operations);
    }

    public List<Operation> normalized() {
        if (!schemas.contains(PATCH_OP_SCHEMA)) {
            throw ScimPatchException.invalidValue(
                    "The patch request must declare the schema " + PATCH_OP_SCHEMA);
        }
        if (operations.isEmpty()) {
            throw ScimPatchException.invalidValue("The patch request must contain operations");
        }
        List<Operation> normalized = new ArrayList<>();
        for (Operation operation : operations) {
            normalized.addAll(operation.normalize());
        }
        return List.copyOf(normalized);
    }

    public enum PatchOp {
        ADD,
        REPLACE,
        REMOVE
    }

    public record Operation(String op, String path, JsonNode value) {

        public PatchOp operation() {
            if (op == null || op.isBlank()) {
                throw ScimPatchException.invalidValue("Each patch operation requires an op");
            }
            try {
                return PatchOp.valueOf(op.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw ScimPatchException.invalidValue("Unsupported patch op: " + op);
            }
        }

        List<Operation> normalize() {
            PatchOp patchOp = operation();
            String normalizedPath = path == null || path.isBlank() ? null : path.trim();
            if (patchOp == PatchOp.REMOVE) {
                if (normalizedPath == null) {
                    throw ScimPatchException.invalidPath(path);
                }
                return List.of(new Operation(patchOp.name(), normalizedPath, value));
            }
            if (normalizedPath != null) {
                return List.of(new Operation(patchOp.name(), normalizedPath, value));
            }
            if (value == null || !value.isObject()) {
                throw ScimPatchException.invalidValue(
                        "A patch operation without a path requires an object value");
            }
            List<Operation> expanded = new ArrayList<>();
            for (String property : value.propertyNames()) {
                expanded.add(new Operation(patchOp.name(), property, value.get(property)));
            }
            return List.copyOf(expanded);
        }
    }
}