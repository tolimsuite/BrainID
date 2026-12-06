package cn.tolim.brainid.communal.data.idm.userops;

import java.util.Locale;

public enum UserExportColumn {

    ID("id", "id"),
    USERNAME("username", "username"),
    DISPLAY_NAME("displayname", "displayName"),
    EMAIL("email", "email"),
    MOBILE("mobile", "mobile"),
    EMPLOYEE_NUMBER("employeenumber", "employeeNumber"),
    USER_TYPE("usertype", "userType"),
    DEPARTMENT_ID("departmentid", "departmentId"),
    DEPARTMENT("department", "department"),
    JOB_TITLE("jobtitle", "jobTitle"),
    ORG_ID("orgid", "orgId"),
    STATUS("status", "status"),
    CREATED_DATE("createddate", "createdDate"),
    LAST_LOGIN_TIME("lastlogintime", "lastLoginTime");

    private final String sqlColumn;

    private final String label;

    UserExportColumn(String sqlColumn, String label) {
        this.sqlColumn = sqlColumn;
        this.label = label;
    }

    public String sqlColumn() {
        return sqlColumn;
    }

    public String label() {
        return label;
    }

    public static UserExportColumn byLabel(String label) {
        String normalized = label == null ? "" : label.trim().toLowerCase(Locale.ROOT);
        for (UserExportColumn column : values()) {
            if (column.label.toLowerCase(Locale.ROOT).equals(normalized)) {
                return column;
            }
        }
        return null;
    }
}