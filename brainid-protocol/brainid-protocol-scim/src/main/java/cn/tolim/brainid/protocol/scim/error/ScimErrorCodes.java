package cn.tolim.brainid.protocol.scim.error;

public final class ScimErrorCodes {

    public static final String INVALID_FILTER = "SCIM_INVALID_FILTER";
    public static final String INVALID_PATH = "SCIM_INVALID_PATH";
    public static final String INVALID_VALUE = "SCIM_INVALID_VALUE";
    public static final String INVALID_SYNTAX = "SCIM_INVALID_SYNTAX";
    public static final String MUTABILITY = "SCIM_MUTABILITY";
    public static final String UNIQUENESS = "SCIM_UNIQUENESS";
    public static final String TOO_MANY = "SCIM_TOO_MANY";
    public static final String PRECONDITION_FAILED = "SCIM_PRECONDITION_FAILED";
    public static final String UNSUPPORTED_MEDIA_TYPE = "SCIM_UNSUPPORTED_MEDIA_TYPE";
    public static final String USER_NOT_FOUND = "SCIM_USER_NOT_FOUND";
    public static final String GROUP_NOT_FOUND = "SCIM_GROUP_NOT_FOUND";
    public static final String MEMBER_NOT_FOUND = "SCIM_MEMBER_NOT_FOUND";
    public static final String TENANT_REQUIRED = "SCIM_TENANT_REQUIRED";
    public static final String TENANT_FORBIDDEN = "SCIM_TENANT_FORBIDDEN";
    public static final String UNAUTHORIZED = "SCIM_UNAUTHORIZED";
    public static final String FORBIDDEN = "SCIM_FORBIDDEN";

    private ScimErrorCodes() {
    }
}