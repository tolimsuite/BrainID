package cn.tolim.brainid.core.tenant.error;

public final class TenantErrorCodes {

    public static final String TENANT_CODE_TAKEN = "TENANT_CODE_TAKEN";
    public static final String TENANT_NOT_FOUND = "TENANT_NOT_FOUND";
    public static final String TENANT_REQUIRED = "TENANT_REQUIRED";
    public static final String TENANT_DISABLED = "TENANT_DISABLED";
    public static final String TENANT_MEMBER_EXISTS = "TENANT_MEMBER_EXISTS";
    public static final String TENANT_MEMBER_NOT_FOUND = "TENANT_MEMBER_NOT_FOUND";
    public static final String TENANT_MEMBER_ACCOUNT_NOT_FOUND = "TENANT_MEMBER_ACCOUNT_NOT_FOUND";
    public static final String ORG_UNIT_NOT_FOUND = "ORG_UNIT_NOT_FOUND";
    public static final String ORG_UNIT_CODE_TAKEN = "ORG_UNIT_CODE_TAKEN";
    public static final String ORG_UNIT_PARENT_NOT_FOUND = "ORG_UNIT_PARENT_NOT_FOUND";
    public static final String ORG_UNIT_PARENT_TENANT_MISMATCH = "ORG_UNIT_PARENT_TENANT_MISMATCH";
    public static final String ORG_UNIT_MEMBER_EXISTS = "ORG_UNIT_MEMBER_EXISTS";
    public static final String ORG_UNIT_MEMBER_NOT_FOUND = "ORG_UNIT_MEMBER_NOT_FOUND";
    public static final String ORG_UNIT_MEMBER_ACCOUNT_NOT_FOUND = "ORG_UNIT_MEMBER_ACCOUNT_NOT_FOUND";

    private TenantErrorCodes() {
    }
}