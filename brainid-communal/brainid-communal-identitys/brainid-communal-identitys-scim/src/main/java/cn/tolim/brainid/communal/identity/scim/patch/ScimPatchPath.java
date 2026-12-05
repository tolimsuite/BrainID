package cn.tolim.brainid.communal.identity.scim.patch;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record ScimPatchPath(
        String attribute,
        String subAttribute,
        String filterAttribute,
        String filterValue) {

    private static final Pattern PATH = Pattern.compile(
            "^([A-Za-z][A-Za-z0-9]*)(?:\\[([A-Za-z][A-Za-z0-9.]*) +eq +\"([^\"]*)\"\\])?"
                    + "(?:\\.([A-Za-z][A-Za-z0-9.]*))?$");

    public static ScimPatchPath parse(String path) {
        if (path == null || path.isBlank()) {
            throw ScimPatchException.invalidPath(path);
        }
        Matcher matcher = PATH.matcher(path.trim());
        if (!matcher.matches()) {
            throw ScimPatchException.invalidPath(path);
        }
        return new ScimPatchPath(
                matcher.group(1),
                matcher.group(4),
                matcher.group(2),
                matcher.group(3));
    }

    public boolean filtered() {
        return filterAttribute != null;
    }

    public boolean hasSubAttribute() {
        return subAttribute != null;
    }

    public String requireSubAttribute(String path) {
        if (subAttribute == null) {
            throw ScimPatchException.invalidPath(path);
        }
        return subAttribute;
    }
}