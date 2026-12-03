package cn.tolim.brainid.platform.sdk.manifest.model;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

final class BrainIdManifestValidator {

    private static final Pattern PERMISSION =
            Pattern.compile("^[a-z][a-z0-9_.:-]{1,199}$");
    private static final Pattern DATASET =
            Pattern.compile("^[a-z][a-z0-9_]{1,63}$");
    private static final Pattern ACTION =
            Pattern.compile("^[a-z][a-z0-9_]{0,19}$");
    private static final Pattern FIELD =
            Pattern.compile("^[a-z][a-z0-9_]{0,63}$");

    private BrainIdManifestValidator() {
    }

    static void validate(
            String appId,
            String appName,
            List<ManifestApiPermission> apiPermissions,
            List<ManifestMenuPermission> menuPermissions,
            List<ManifestButtonPermission> buttonPermissions,
            List<ManifestDataPermission> dataPermissions) {
        if (appId == null || appId.isBlank()) {
            throw invalid("appId is required");
        }
        if (appName == null || appName.isBlank()) {
            throw invalid("appName is required");
        }
        Set<String> permissionCodes = new HashSet<>();
        Set<String> menuCodes = new HashSet<>();
        for (ManifestApiPermission api : apiPermissions) {
            if (api == null) {
                throw invalid("apiPermissions must not contain null");
            }
            requirePermission(api.code(), "apiPermissions.code");
            requireName(api.name(), "apiPermissions.name");
            requireText(api.method(), "apiPermissions.method");
            requirePath(api.path(), "apiPermissions.path");
            add(permissionCodes, api.code(), "permission");
        }
        for (ManifestMenuPermission menu : menuPermissions) {
            if (menu == null) {
                throw invalid("menuPermissions must not contain null");
            }
            requirePermission(menu.code(), "menuPermissions.code");
            requireName(menu.name(), "menuPermissions.name");
            if (menu.path() != null) {
                requirePath(menu.path(), "menuPermissions.path");
            }
            add(permissionCodes, menu.code(), "permission");
            menuCodes.add(menu.code());
        }
        for (ManifestButtonPermission button : buttonPermissions) {
            if (button == null) {
                throw invalid("buttonPermissions must not contain null");
            }
            requirePermission(button.code(), "buttonPermissions.code");
            requireName(button.name(), "buttonPermissions.name");
            add(permissionCodes, button.code(), "permission");
        }
        for (ManifestMenuPermission menu : menuPermissions) {
            if (menu.parent() != null && !menuCodes.contains(menu.parent())) {
                throw invalid("menu parent is not defined: " + menu.parent());
            }
        }
        for (ManifestButtonPermission button : buttonPermissions) {
            if (button.parent() != null && !menuCodes.contains(button.parent())) {
                throw invalid("button parent is not defined: " + button.parent());
            }
        }

        Set<String> dataCodes = new HashSet<>();
        for (ManifestDataPermission data : dataPermissions) {
            if (data == null) {
                throw invalid("dataPermissions must not contain null");
            }
            requirePermission(data.code(), "dataPermissions.code");
            requireName(data.name(), "dataPermissions.name");
            if (data.dataset() == null || !DATASET.matcher(data.dataset()).matches()) {
                throw invalid("data dataset is invalid: " + data.dataset());
            }
            add(permissionCodes, data.code(), "permission");
            add(dataCodes, data.dataset(), "dataset");
            Set<String> actions = new HashSet<>();
            for (String action : data.actions()) {
                if (action == null || !ACTION.matcher(action).matches()) {
                    throw invalid("data action is invalid: " + action);
                }
                add(actions, action, "data action");
            }
            Set<String> fields = new HashSet<>();
            for (String field : data.fields()) {
                if (field == null || !FIELD.matcher(field).matches()) {
                    throw invalid("data field is invalid: " + field);
                }
                add(fields, field, "data field");
            }
        }
    }

    private static void requirePermission(String value, String name) {
        if (value == null || !PERMISSION.matcher(value).matches()) {
            throw invalid(name + " is invalid: " + value);
        }
    }

    private static void requireName(String value, String name) {
        requireText(value, name);
        if (value.length() > 200) {
            throw invalid(name + " must not exceed 200 characters");
        }
    }

    private static void requirePath(String value, String name) {
        if (value == null || !value.startsWith("/")) {
            throw invalid(name + " must start with /: " + value);
        }
        if (value.length() > 500) {
            throw invalid(name + " must not exceed 500 characters");
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw invalid(name + " is required");
        }
    }

    private static void add(Set<String> values, String value, String name) {
        if (!values.add(value)) {
            throw invalid(name + " is duplicated: " + value);
        }
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(message);
    }
}
