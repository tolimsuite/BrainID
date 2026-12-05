package cn.tolim.brainid.communal.identity.scim.patch;

import cn.tolim.brainid.communal.core.error.ValidationException;

public class ScimPatchException extends ValidationException {

    private static final long serialVersionUID = 5487404971642470422L;

    public static final String TYPE_INVALID_PATH = "invalidPath";
    public static final String TYPE_INVALID_VALUE = "invalidValue";

    private final String scimType;

    private ScimPatchException(String code, String scimType, String message) {
        super(code, message);
        this.scimType = scimType;
    }

    public static ScimPatchException invalidPath(String path) {
        return new ScimPatchException("SCIM_INVALID_PATH", TYPE_INVALID_PATH,
                "The patch path is not supported: " + path);
    }

    public static ScimPatchException invalidValue(String message) {
        return new ScimPatchException("SCIM_INVALID_VALUE", TYPE_INVALID_VALUE, message);
    }

    public String getScimType() {
        return scimType;
    }
}